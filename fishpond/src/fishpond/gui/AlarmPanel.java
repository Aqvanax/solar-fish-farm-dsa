package fishpond.gui;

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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.Timer;

/**
 * F3 tab: replays one day of sensor readings for all 4 tanks with a fault
 * injected into one of them. Before the replay it already shows the fault, its
 * time and the chosen F1 plan of every tank (the same four planners as the F1
 * tab); the replay adds sensor / expected / real oxygen of the faulty tank and
 * the alert board (priority queue).
 */
@SuppressWarnings("serial") // Swing panels are never serialised here.
final class AlarmPanel extends JPanel {

    private static final String[] SCENARIOS = {"No fault", "Aerator fails at 00:00",
            "Aerator fails at 10:00", "Sensor drifts 0.5 mg/L/h from 05:00", "Spikes + 2% missing readings"};
    private static final int MINUTES_PER_TICK = 10;
    /** The plan the farm screen uses, so both screens start with the same day. */
    private static final String FARM_SCREEN_PLAN = "Greedy, all tanks";
    /** No margin, as on the farm screen (the discrete model rounds oxygen down). */
    private static final double PLANNING_MARGIN = 0.0;
    /** Shared farm battery at dawn, as on the farm screen. */
    private static final double FARM_START_BATTERY = 6.0;

    private static final int NO_ALARM = -1;
    private static final int STORY_WIDTH = 430;
    private static final Color FAULT_COLOR = new Color(0x8c564b);
    private static final Color NEEDED_COLOR = new Color(0x1f77b4);
    private static final Color ALARM_COLOR = new Color(0xd62728);

    private final Farm farm;
    private final JTextField date = new JTextField("2024-12-10", 9);
    private final JComboBox<String> planner = new JComboBox<>(
            SchedulePanel.schedulers().keySet().toArray(new String[0]));
    private final JComboBox<String> scenario = new JComboBox<>(SCENARIOS);
    private final JComboBox<String> faultyTank = new JComboBox<>(new String[] {"tank 1", "tank 2", "tank 3", "tank 4"});
    private final TimelineChart chart = new TimelineChart();
    private final DefaultListModel<String> board = new DefaultListModel<>();
    private final DefaultListModel<String> log = new DefaultListModel<>();
    private final JLabel clock = new JLabel("--:--");
    private final JLabel story = new JLabel(" ");
    private Timer timer;

    AlarmPanel(Farm farm) {
        super(new BorderLayout(6, 6));
        this.farm = farm;
        planner.setSelectedItem(FARM_SCREEN_PLAN);
        scenario.setSelectedIndex(1);
        faultyTank.setSelectedIndex(1);
        JButton play = new JButton("Replay");
        play.addActionListener(e -> play(true));
        JButton instant = new JButton("Whole day now");
        instant.addActionListener(e -> play(false));
        date.addActionListener(e -> preview());
        planner.addActionListener(e -> preview());
        scenario.addActionListener(e -> preview());
        faultyTank.addActionListener(e -> preview());
        JPanel controls = Forms.controls(Forms.form("Day (2024):", date, "F1 plan:", planner, "Fault:", scenario, "Faulty tank:", faultyTank,
                "Clock:", clock), Forms.row(play, instant));
        story.setBorder(BorderFactory.createEmptyBorder(6, 6, 2, 6));
        JPanel north = new JPanel(new BorderLayout());
        north.add(controls, BorderLayout.NORTH);
        north.add(story, BorderLayout.SOUTH);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(new JLabel("Alert board (urgent first, then shortest rescue time); below: log"),
                BorderLayout.NORTH);
        JSplitPane lists = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(new JList<>(board)),
                new JScrollPane(new JList<>(log)));
        lists.setResizeWeight(0.5);
        bottom.add(lists, BorderLayout.CENTER);
        bottom.setPreferredSize(new Dimension(560, 300));

        add(north, BorderLayout.NORTH);
        add(new JScrollPane(chart), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        preview();
    }

    private String planName() {
        return (String) planner.getSelectedItem();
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

    /** What is known before the replay: the fault, its time and the plan of every tank. */
    private void preview() {
        List<TankRun> runs = prepare();
        if (!runs.isEmpty()) {
            clock.setText("00:00");
            draw(runs, faultyTank.getSelectedIndex(), 0, NO_ALARM);
        }
    }

    /** Stops a running replay and builds the day for all tanks; empty if the date is not valid. */
    private List<TankRun> prepare() {
        LocalDate day = Forms.day(this, date, Forms.FIRST_DAY, Forms.LAST_DAY);
        if (day == null) {
            return List.of();
        }
        if (timer != null) {
            timer.stop();
        }
        board.clear();
        log.clear();
        List<TankRun> runs = new ArrayList<>();
        int bad = faultyTank.getSelectedIndex();
        boolean[][] on = SchedulePanel.schedulers().get(planName()).plan(DiscretizedFarmDayModel.standard(
                farm.withPlanningMargin(PLANNING_MARGIN), day, 6.5, FARM_START_BATTERY)).on();
        for (int i = 0; i < farm.params().tankCount(); i++) {
            TankDay td = farm.tankDay(day, i);
            DiscretizedTankDayModel m = DiscretizedTankDayModel.standard(farm, td, 6.5, 2.0);
            TankSchedule plan = new TankSchedule(on[i]);
            SensorStream.Faults f = i == bad ? faults() : SensorStream.Faults.none();
            runs.add(new TankRun(m, plan, SensorStream.generate(farm, td, plan, 6.5, f, 0.03, 1 + i),
                    new TankMonitor(i, m, TankMonitor.Settings.defaults())));
        }
        story.setText(Forms.wrap(FaultStory.describe(faults(), bad, on[bad]), STORY_WIDTH));
        return runs;
    }

    void play(boolean animate) {
        List<TankRun> runs = prepare();
        if (runs.isEmpty()) {
            return;
        }
        int bad = faultyTank.getSelectedIndex();
        AlertBoard alerts = new AlertBoard();
        int[] minute = {0};
        int[] firstAlarm = {NO_ALARM};
        Runnable step = () -> {
            int end = Math.min(SensorStream.MINUTES_PER_DAY, minute[0] + MINUTES_PER_TICK);
            for (; minute[0] < end; minute[0]++) {
                if (feed(runs, alerts, minute[0]) && firstAlarm[0] == NO_ALARM) {
                    firstAlarm[0] = minute[0];
                }
            }
            clock.setText(String.format("%02d:%02d", minute[0] / 60, minute[0] % 60));
            draw(runs, bad, minute[0], firstAlarm[0]);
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

    /** Feeds one minute to every monitor; true if any of them raised an alert. */
    private boolean feed(List<TankRun> runs, AlertBoard alerts, int min) {
        int before = log.size();
        for (TankRun r : runs) {
            SensorStream.Trace t = r.trace();
            r.monitor().update(min, t.reading()[min], t.expected()[min], t.aeratorPowerKw()[min],
                    r.plan().on(min / 15)).ifPresent(a -> {
                        alerts.raise(a);
                        log.add(0, describe(a));
                    });
        }
        return log.size() > before;
    }

    private void draw(List<TankRun> runs, int tank, int upTo, int firstAlarm) {
        TankRun r = runs.get(tank);
        SensorStream.Trace t = r.trace();
        chart.clear();
        chart.addEvents("What happens in tank " + (tank + 1), events(r.plan().aeratorOn(), upTo, firstAlarm));
        chart.addLine("Tank " + (tank + 1) + " oxygen (mg/L)", 0, 9, r.model().oxygenThresholdMgL(), List.of(
                new TimelineChart.Series("real (simulated)", cut(t.truth(), upTo), new Color(0xbbbbbb)),
                new TimelineChart.Series("expected from plan", cut(t.expected(), upTo), new Color(0x2ca02c)),
                new TimelineChart.Series("sensor", cut(t.reading(), upTo), new Color(0x1f77b4))));
        chart.addLine("Tank " + (tank + 1) + " aerator power (kW)", 0, Math.max(0.1, farm.params().aeratorKw() * 1.2), Double.NaN,
                List.of(new TimelineChart.Series("measured", cut(t.aeratorPowerKw(), upTo), new Color(0x9467bd))));
        String[] names = new String[runs.size()];
        boolean[][] on = new boolean[runs.size()][];
        for (int i = 0; i < names.length; i++) {
            names[i] = "tank " + (i + 1) + (i == tank && scenario.getSelectedIndex() != 0 ? " (fault)" : "");
            on[i] = runs.get(i).plan().aeratorOn();
        }
        chart.addOnOff("F1 plan (" + planName() + "): when each aerator should be ON (blue)", names, on, new Color(0x1f77b4));
    }

    private List<TimelineChart.Event> events(boolean[] planOn, int upTo, int firstAlarm) {
        SensorStream.Faults f = faults();
        List<TimelineChart.Event> events = new ArrayList<>();
        int fault = Math.max(f.aeratorFailsAtMinute(), f.driftStartsAtMinute());
        String always = f.spikeEveryMinutes() > 0 ? "wrong and missing values all day" : "none";
        events.add(new TimelineChart.Event("fault", fault,
                fault < 0 ? always : FaultStory.clock(fault) + " fault starts", FAULT_COLOR));
        if (f.aeratorFailsAtMinute() >= 0) {
            int needed = FaultStory.firstNeededMinute(f, planOn);
            events.add(new TimelineChart.Event("plan", needed, needed < 0 ? "stays OFF for the rest of the day"
                    : FaultStory.clock(needed) + " aerator should be ON", NEEDED_COLOR));
        }
        String quiet = upTo >= SensorStream.MINUTES_PER_DAY ? "none" : "none yet";
        events.add(new TimelineChart.Event("alarm", firstAlarm,
                firstAlarm == NO_ALARM ? quiet : FaultStory.clock(firstAlarm) + " first alarm", ALARM_COLOR));
        return events;
    }

    /** Minutes not replayed yet become NaN, which the chart leaves blank. */
    private static double[] cut(double[] v, int upTo) {
        double[] out = v.clone();
        Arrays.fill(out, Math.min(upTo, out.length), out.length, Double.NaN);
        return out;
    }

    private static String describe(Alert a) {
        String kind = switch (a.kind()) {
            case LOW_OXYGEN -> "OXYGEN BELOW 5";
            case AERATOR_FAILED -> "AERATOR FAILED";
            case SENSOR_DRIFT -> "check sensor (drift)";
            case FAST_DROP_UNKNOWN -> "fast drop, cause unknown";
        };
        return String.format("%02d:%02d  tank %d  %s (%s) | rescue in %d min", a.minute() / 60,
                a.minute() % 60, a.tank() + 1, kind, a.tier() == 1 ? "level check" : "plan check", a.rescueMinutes());
    }
}
