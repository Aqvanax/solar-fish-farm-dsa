package fishpond.gui;

import fishpond.f1.SingleTankDp;
import fishpond.f1.TankSchedule;
import fishpond.f3.Alert;
import fishpond.f3.AlertBoard;
import fishpond.f3.TankMonitor;
import fishpond.sim.DiscretizedTankDayModel;
import fishpond.sim.Farm;
import fishpond.sim.SensorStream;
import fishpond.sim.TankDay;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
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

    private static final String[] SCENARIOS = {"Không sự cố", "Máy sục hỏng lúc 00:00 (demo chính)",
            "Máy sục hỏng lúc 10:00", "Cảm biến trôi 0.5 mg/L/h từ 05:00", "Nhiễu gai + mất 2% số đo"};
    private static final int MINUTES_PER_TICK = 10;
    /** Recommended margin from experiment F1.2; the monitor itself watches the real 5 mg/L line. */
    private static final double PLANNING_MARGIN = 0.5;

    private final Farm farm;
    private final JTextField date = new JTextField("2024-12-10", 9);
    private final JComboBox<String> scenario = new JComboBox<>(SCENARIOS);
    private final JComboBox<String> faultyTank = new JComboBox<>(new String[] {"bể 1", "bể 2", "bể 3", "bể 4"});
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
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(new JLabel("Ngày (2024):"));
        controls.add(date);
        controls.add(new JLabel("Sự cố:"));
        controls.add(scenario);
        controls.add(new JLabel("ở"));
        controls.add(faultyTank);
        JButton play = new JButton("Phát lại");
        play.addActionListener(e -> play(true));
        JButton instant = new JButton("Cả ngày ngay");
        instant.addActionListener(e -> play(false));
        controls.add(play);
        controls.add(instant);
        controls.add(clock);

        JPanel right = new JPanel(new BorderLayout());
        right.add(new JLabel("Bảng cảnh báo (khẩn trước, thời gian cứu ngắn trước)"), BorderLayout.NORTH);
        JSplitPane lists = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(new JList<>(board)),
                new JScrollPane(new JList<>(log)));
        lists.setResizeWeight(0.5);
        right.add(lists, BorderLayout.CENTER);
        right.setPreferredSize(new Dimension(470, 400));

        add(controls, BorderLayout.NORTH);
        add(new JScrollPane(chart), BorderLayout.CENTER);
        add(right, BorderLayout.EAST);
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
            JOptionPane.showMessageDialog(this, "Nhập ngày năm 2024 dạng yyyy-mm-dd.");
            return;
        }
        if (timer != null) {
            timer.stop();
        }
        List<TankRun> runs = new ArrayList<>();
        int bad = faultyTank.getSelectedIndex();
        for (int i = 0; i < farm.params().tankCount(); i++) {
            TankDay td = farm.tankDay(day, i);
            DiscretizedTankDayModel m = DiscretizedTankDayModel.standard(farm, td, 6.5, 2.0);
            TankSchedule plan = new SingleTankDp().plan(DiscretizedTankDayModel.standard(
                    farm.withPlanningMargin(PLANNING_MARGIN), td, 6.5, 2.0));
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
        chart.addLine("Oxy bể " + (tank + 1) + " (mg/L)", 0, 9, r.model().oxygenThresholdMgL(), List.of(
                new TimelineChart.Series("thật (hệ thống không thấy)", cut(t.truth(), upTo), new Color(0xbbbbbb)),
                new TimelineChart.Series("mô hình dự kiến", cut(t.expected(), upTo), new Color(0x2ca02c)),
                new TimelineChart.Series("số đo", cut(t.reading(), upTo), new Color(0x1f77b4))));
        chart.addLine("Công suất máy sục (kW)", 0, Math.max(0.1, farm.params().aeratorKw() * 1.2), Double.NaN,
                List.of(new TimelineChart.Series("đo được", cut(t.aeratorPowerKw(), upTo), new Color(0x9467bd))));
        chart.addOnOff("Lịch DP (biên 0.5)", new String[] {"máy sục " + (tank + 1)},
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
            case LOW_OXYGEN -> "oxy dưới ngưỡng";
            case AERATOR_FAILED -> "MÁY SỤC HỎNG";
            case SENSOR_DRIFT -> "kiểm tra cảm biến (trôi số)";
            case FAST_DROP_UNKNOWN -> "oxy tụt nhanh, chưa rõ lý do";
        };
        return String.format("%02d:%02d  bể %d  tầng %d  %s  | cứu trong %d phút", a.minute() / 60,
                a.minute() % 60, a.tank() + 1, a.tier(), kind, a.rescueMinutes());
    }
}
