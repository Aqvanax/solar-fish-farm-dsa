package fishpond.gui;

import fishpond.f1.UrgencyGreedy;
import fishpond.f1.TankSchedule;
import fishpond.f3.Alert;
import fishpond.f3.AlertBoard;
import fishpond.f3.TankMonitor;
import fishpond.sim.DiscretizedFarmDayModel;
import fishpond.sim.DiscretizedTankDayModel;
import fishpond.sim.Farm;
import fishpond.sim.SensorStream;
import fishpond.sim.TankDay;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.Timer;

/**
 * F3 tab: replays one day of sensor readings for all 4 tanks with a fault
 * injected into one of them. Shows reading / model expectation / truth for the
 * chosen tank and the alert board sorted by rescue time (priority queue).
 */
@SuppressWarnings("serial") // Swing panels are never serialised here.
final class AlarmPanel extends JPanel {

    private static final String[] SCENARIOS = {"No fault", "Aerator fails at 00:00 (main demo)",
            "Aerator fails at 10:00", "Sensor drifts 0.5 mg/L/h from 05:00", "Spikes + 2% missing readings"};
    private static final int MINUTES_PER_TICK = 10;
    /** Same plan as the farm screen: the farm greedy, no margin (the discrete model rounds oxygen down). */
    private static final double PLANNING_MARGIN = 0.0;
    /** Shared farm battery at dawn, as on the farm screen. */
    private static final double FARM_START_BATTERY = 6.0;

    private final Farm farm;
    private final JTextField date = new JTextField("2024-12-10", 9);
    private final JComboBox<String> scenario = new JComboBox<>(SCENARIOS);
    private final JComboBox<String> faultyTank = new JComboBox<>(new String[] {"tank 1", "tank 2", "tank 3", "tank 4"});
    private final TimelineChart chart = new TimelineChart();
    private final DefaultListModel<String> board = new DefaultListModel<>();
    private final DefaultListModel<String> log = new DefaultListModel<>();
    private final JLabel clock = new JLabel("--:--");
    private Timer timer;

    AlarmPanel(Farm farm) {
        super(new BorderLayout(6, 6));
        this.farm = farm;
        scenario.setSelectedIndex(1);
        faultyTank.setSelectedIndex(1);
        JButton play = new JButton("Replay");
        play.addActionListener(e -> play(true));
        JButton instant = new JButton("Whole day now");
        instant.addActionListener(e -> play(false));
        JPanel controls = Forms.controls(Forms.form("Day (2024):", date, "Fault:", scenario, "In:", faultyTank,
                "Clock:", clock), Forms.row(play, instant));

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(new JLabel("Alert board (urgent first, then shortest rescue time); below: log"),
                BorderLayout.NORTH);
        JSplitPane lists = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(new JList<>(board)),
                new JScrollPane(new JList<>(log)));
        lists.setResizeWeight(0.5);
        bottom.add(lists, BorderLayout.CENTER);
        bottom.setPreferredSize(new Dimension(560, 300));

        add(controls, BorderLayout.NORTH);
        add(new JScrollPane(chart), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
    }

    private SensorStream.Faults faults() {
        return switch (scenario.getSelectedIndex()) {
            case 1 -> new SensorStream.Faults(0, -1, 0, 0, 0);
            case 2 -> new SensorStream.Faults(600, -1, 0, 0, 0);
            case 3 -> new SensorStream.Faults(-1, 300, 0.5, 0, 0);
            case 4 -> new SensorStream.Faults(-1, -1, 0, 45, 0.02);
            default -> SensorStream.Faults.none();
        };
    }

    private record TankRun(DiscretizedTankDayModel model, TankSchedule plan, SensorStream.Trace trace,
            TankMonitor monitor) {
    }

    void play(boolean animate) {
        LocalDate day;
        try {
            day = LocalDate.parse(date.getText().trim());
        } catch (DateTimeParseException e) {
            JOptionPane.showMessageDialog(this, "Enter a 2024 date as yyyy-mm-dd.");
            return;
        }
        if (timer != null) {
            timer.stop();
        }
        List<TankRun> runs = new ArrayList<>();
        int bad = faultyTank.getSelectedIndex();
        boolean[][] on = new UrgencyGreedy().plan(DiscretizedFarmDayModel.standard(
                farm.withPlanningMargin(PLANNING_MARGIN), day, 6.5, FARM_START_BATTERY)).on();
        for (int i = 0; i < farm.params().tankCount(); i++) {
            TankDay td = farm.tankDay(day, i);
            DiscretizedTankDayModel m = DiscretizedTankDayModel.standard(farm, td, 6.5, 2.0);
            TankSchedule plan = new TankSchedule(on[i]);
            SensorStream.Faults f = i == bad ? faults() : SensorStream.Faults.none();
            runs.add(new TankRun(m, plan, SensorStream.generate(farm, td, plan, 6.5, f, 0.03, 1 + i),
                    new TankMonitor(i, m, TankMonitor.Settings.defaults())));
        }
        AlertBoard alerts = new AlertBoard();
        board.clear();
        log.clear();
        int[] minute = {0};
        Runnable step = () -> {
            int end = Math.min(SensorStream.MINUTES_PER_DAY, minute[0] + MINUTES_PER_TICK);
            for (; minute[0] < end; minute[0]++) {
                feed(runs, alerts, minute[0]);
            }
            clock.setText(String.format("%02d:%02d", minute[0] / 60, minute[0] % 60));
            draw(runs.get(bad), bad, minute[0]);
            board.clear();
            alerts.sorted().forEach(a -> board.addElement(describe(a)));
        };
        if (!animate) {
            while (minute[0] < SensorStream.MINUTES_PER_DAY) {
                step.run();
            }
            return;
        }
        timer = new Timer(40, e -> {
            step.run();
            if (minute[0] >= SensorStream.MINUTES_PER_DAY) {
                ((Timer) e.getSource()).stop();
            }
        });
        timer.start();
    }

    private void feed(List<TankRun> runs, AlertBoard alerts, int min) {
        for (TankRun r : runs) {
            SensorStream.Trace t = r.trace();
            r.monitor().update(min, t.reading()[min], t.expected()[min], t.aeratorPowerKw()[min],
                    r.plan().on(min / 15)).ifPresent(a -> {
                        alerts.raise(a);
                        log.add(0, describe(a));
                    });
        }
    }

    private void draw(TankRun r, int tank, int upTo) {
        SensorStream.Trace t = r.trace();
        chart.clear();
        chart.addLine("Tank " + (tank + 1) + " O2 (mg/L)", 0, 9, r.model().oxygenThresholdMgL(), List.of(
                new TimelineChart.Series("truth (hidden)", cut(t.truth(), upTo), new Color(0xbbbbbb)),
                new TimelineChart.Series("model", cut(t.expected(), upTo), new Color(0x2ca02c)),
                new TimelineChart.Series("reading", cut(t.reading(), upTo), new Color(0x1f77b4))));
        chart.addLine("Aerator power (kW)", 0, Math.max(0.1, farm.params().aeratorKw() * 1.2), Double.NaN,
                List.of(new TimelineChart.Series("measured", cut(t.aeratorPowerKw(), upTo), new Color(0x9467bd))));
        chart.addOnOff("Farm plan (greedy)", new String[] {"aerator " + (tank + 1)},
                new boolean[][] {r.plan().aeratorOn()}, new Color(0x1f77b4));
    }

    /** Minutes not replayed yet become NaN, which the chart leaves blank. */
    private static double[] cut(double[] v, int upTo) {
        double[] out = v.clone();
        Arrays.fill(out, Math.min(upTo, out.length), out.length, Double.NaN);
        return out;
    }

    private static String describe(Alert a) {
        String kind = switch (a.kind()) {
            case LOW_OXYGEN -> "oxygen below threshold";
            case AERATOR_FAILED -> "AERATOR FAILED";
            case SENSOR_DRIFT -> "check sensor (drift)";
            case FAST_DROP_UNKNOWN -> "fast drop, cause unknown";
        };
        return String.format("%02d:%02d  tank %d  tier %d  %s | rescue in %d min", a.minute() / 60,
                a.minute() % 60, a.tank() + 1, a.tier(), kind, a.rescueMinutes());
    }
}
