package fishpond.gui;

import fishpond.baseline.FixedHoursScheduler;
import fishpond.baseline.SyntheticPumpJobs;
import fishpond.f2.EdfScheduler;
import fishpond.f2.MaxFlowPumpScheduler;
import fishpond.f2.PumpAssignment;
import fishpond.f2.PumpJob;
import fishpond.f2.PumpScheduler;
import fishpond.sim.Farm;
import fishpond.sim.PumpWorkload;
import fishpond.sim.WeatherYear;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

/**
 * F2 tab: deferrable pump jobs (water exchange, filter backflush, solids
 * flush, panel cleaning) placed into slots where wasted solar runs them free.
 * Compares fixed hours, EDF and max flow, and draws day 1 of the chosen one.
 */
@SuppressWarnings("serial") // Swing panels are never serialised here.
final class PumpPanel extends JPanel {

    private final WeatherYear weather;
    private final JTextField start = new JTextField("2024-04-08", 9);
    private final JComboBox<Integer> tanks = new JComboBox<>(new Integer[] {4, 8, 12, 16, 20});
    private final JComboBox<String> shown = new JComboBox<>(schedulers().keySet().toArray(String[]::new));
    private final TimelineChart chart = new TimelineChart();
    private final DefaultTableModel table = new DefaultTableModel(new String[] {
            "Cách xếp", "Lượt bơm miễn phí", "Lượt cần", "Thời gian (ms)"}, 0);

    PumpPanel(WeatherYear weather) {
        super(new BorderLayout(6, 6));
        this.weather = weather;
        shown.setSelectedItem("Luồng cực đại (Edmonds–Karp)");
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(new JLabel("Tuần bắt đầu (2024):"));
        controls.add(start);
        controls.add(new JLabel("Số bể:"));
        controls.add(tanks);
        controls.add(new JLabel("Vẽ ngày 1 theo:"));
        controls.add(shown);
        JButton run = new JButton("Chạy 7 ngày");
        run.addActionListener(e -> run());
        controls.add(run);

        JTable results = new JTable(table);
        JScrollPane tableScroll = new JScrollPane(results);
        tableScroll.setColumnHeaderView(results.getTableHeader());
        tableScroll.setPreferredSize(new Dimension(900, 100));
        add(controls, BorderLayout.NORTH);
        add(new JScrollPane(chart), BorderLayout.CENTER);
        add(tableScroll, BorderLayout.SOUTH);
    }

    private static Map<String, PumpScheduler> schedulers() {
        Map<String, PumpScheduler> s = new LinkedHashMap<>();
        s.put("Giờ cố định từ 06:00", new FixedHoursScheduler());
        s.put("EDF (priority queue)", new EdfScheduler());
        s.put("Luồng cực đại (Edmonds–Karp)", new MaxFlowPumpScheduler());
        return s;
    }

    void run() {
        LocalDate day;
        try {
            day = LocalDate.parse(start.getText().trim());
        } catch (DateTimeParseException e) {
            JOptionPane.showMessageDialog(this, "Nhập ngày năm 2024 dạng yyyy-mm-dd.");
            return;
        }
        SyntheticPumpJobs.Instance in = PumpWorkload.scaledFarm(weather, (Integer) tanks.getSelectedItem(),
                day, 7, true);
        int needed = in.jobs().stream().mapToInt(PumpJob::slotsNeeded).sum();
        table.setRowCount(0);
        PumpAssignment drawn = null;
        for (Map.Entry<String, PumpScheduler> e : schedulers().entrySet()) {
            long t0 = System.nanoTime();
            PumpAssignment a = e.getValue().schedule(in.jobs(), in.freeCapacity());
            double ms = (System.nanoTime() - t0) / 1e6;
            table.addRow(new Object[] {e.getKey(), a.freeSlotsUsed(), needed, String.format("%.2f", ms)});
            if (e.getKey().equals(shown.getSelectedItem())) {
                drawn = a;
            }
        }
        draw(in, drawn);
    }

    /** Day 1 only: free capacity, and one row per job that has a window on day 1. */
    private void draw(SyntheticPumpJobs.Instance in, PumpAssignment a) {
        int day = Farm.SLOTS_PER_DAY;
        double[] cap = new double[day];
        double[] used = new double[day];
        List<String> names = new ArrayList<>();
        List<boolean[]> rows = new ArrayList<>();
        for (int t = 0; t < day; t++) {
            cap[t] = in.freeCapacity()[t];
        }
        for (int j = 0; j < in.jobs().size(); j++) {
            PumpJob job = in.jobs().get(j);
            if (job.earliest() >= day) {
                continue;
            }
            boolean[] row = new boolean[day];
            for (int t = 0; t < day; t++) {
                row[t] = a.runs()[j][t];
                used[t] += row[t] ? 1 : 0;
            }
            names.add(job.name().replace("-d0", ""));
            rows.add(row);
        }
        double top = Math.max(1, Arrays.stream(cap).max().orElse(1));
        chart.clear();
        chart.addLine("Bơm chạy được miễn phí / khung (ngày 1)", 0, top, Double.NaN, List.of(
                new TimelineChart.Series("sức chứa (điện thừa)", cap, new Color(0xff7f0e)),
                new TimelineChart.Series("đã dùng", used, new Color(0x1f77b4))));
        chart.addOnOff("Việc được xếp (ngày 1)", names.toArray(String[]::new), rows.toArray(boolean[][]::new),
                new Color(0x2ca02c));
    }
}
