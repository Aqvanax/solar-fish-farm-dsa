package fishpond.gui;

import fishpond.baseline.AlwaysOnScheduler;
import fishpond.baseline.PerTankFarmScheduler;
import fishpond.baseline.ThresholdScheduler;
import fishpond.f1.FarmSchedule;
import fishpond.f1.MultiTankScheduler;
import fishpond.f1.SequentialScheduler;
import fishpond.f1.UrgencyGreedy;
import fishpond.sim.DiscretizedFarmDayModel;
import fishpond.sim.Farm;
import fishpond.sim.FarmDayResult;
import fishpond.sim.FarmEvaluator;
import fishpond.sim.ModelParams;
import fishpond.sim.WeatherYear;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.IOException;
import java.io.UncheckedIOException;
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
 * F1 tab: pick a day, a scheduler and a safety margin; see each tank's aerator
 * on/off, oxygen (continuous simulation), shared battery and grid price, and a
 * table comparing every scheduler on the same day.
 */
@SuppressWarnings("serial") // Swing panels are never serialised here.
final class SchedulePanel extends JPanel {

    private static final double START_OXYGEN = 6.5;
    private static final double START_BATTERY = 6.0;

    private final Farm farm;
    private final JTextField date = new JTextField("2024-04-08", 9);
    private final JComboBox<String> scheduler;
    private final JComboBox<Double> margin = new JComboBox<>(new Double[] {0.0, 0.25, 0.5, 0.75});
    private final TimelineChart chart = new TimelineChart();
    private final DefaultTableModel table = new DefaultTableModel(new String[] {
            "Cách lập lịch", "Tiền điện (đ)", "Điện lưới (kWh)", "Phút dưới ngưỡng (4 bể)", "Thời gian (ms)"}, 0);
    private final JLabel status = new JLabel(" ");

    SchedulePanel(Farm farm) {
        super(new BorderLayout(6, 6));
        this.farm = farm;
        this.scheduler = new JComboBox<>(schedulers().keySet().toArray(String[]::new));
        scheduler.setSelectedItem("(b) greedy độ khẩn cấp");
        margin.setSelectedItem(0.5);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(new JLabel("Ngày (2024):"));
        controls.add(date);
        controls.add(new JLabel("Cách lập lịch:"));
        controls.add(scheduler);
        controls.add(new JLabel("Biên an toàn (mg/L):"));
        controls.add(margin);
        JButton run = new JButton("Chạy");
        run.addActionListener(e -> run());
        JButton compare = new JButton("So sánh tất cả");
        compare.addActionListener(e -> compare());
        controls.add(run);
        controls.add(compare);

        JTable results = new JTable(table);
        JScrollPane tableScroll = new JScrollPane(results);
        tableScroll.setColumnHeaderView(results.getTableHeader());
        tableScroll.setPreferredSize(new Dimension(900, 130));
        JPanel south = new JPanel(new BorderLayout());
        south.add(tableScroll, BorderLayout.CENTER);
        south.add(status, BorderLayout.SOUTH);

        add(controls, BorderLayout.NORTH);
        add(new JScrollPane(chart), BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);
    }

    static Map<String, MultiTankScheduler> schedulers() {
        Map<String, MultiTankScheduler> s = new LinkedHashMap<>();
        s.put("Luôn bật", new PerTankFarmScheduler(new AlwaysOnScheduler()));
        s.put("Bật theo ngưỡng (+0.5)", new PerTankFarmScheduler(new ThresholdScheduler(0.5)));
        s.put("(b) greedy độ khẩn cấp", new UrgencyGreedy());
        s.put("(a) tuần tự (DP từng bể)", new SequentialScheduler());
        return s;
    }

    void run() {
        LocalDate day = parseDate();
        if (day == null) {
            return;
        }
        String name = (String) scheduler.getSelectedItem();
        Outcome o = evaluate(day, schedulers().get(name), (Double) margin.getSelectedItem());
        show(o);
        table.setRowCount(0);
        addRow(name, o);
    }

    void compare() {
        LocalDate day = parseDate();
        if (day == null) {
            return;
        }
        table.setRowCount(0);
        double m = (Double) margin.getSelectedItem();
        for (Map.Entry<String, MultiTankScheduler> e : schedulers().entrySet()) {
            Outcome o = evaluate(day, e.getValue(), m);
            addRow(e.getKey(), o);
            if (e.getKey().equals(scheduler.getSelectedItem())) {
                show(o);
            }
        }
    }

    private record Outcome(DiscretizedFarmDayModel model, FarmSchedule plan, FarmDayResult result, double ms) {
    }

    private Outcome evaluate(LocalDate day, MultiTankScheduler s, double safetyMargin) {
        Farm planning = planningFarm(safetyMargin);
        DiscretizedFarmDayModel plan = DiscretizedFarmDayModel.standard(planning, day, START_OXYGEN, START_BATTERY);
        DiscretizedFarmDayModel real = DiscretizedFarmDayModel.standard(farm, day, START_OXYGEN, START_BATTERY);
        long start = System.nanoTime();
        FarmSchedule schedule = s.plan(plan);
        double ms = (System.nanoTime() - start) / 1e6;
        double[] oxygen = new double[farm.params().tankCount()];
        Arrays.fill(oxygen, START_OXYGEN);
        FarmDayResult r = new FarmEvaluator(farm).evaluate(real, schedule, oxygen, START_BATTERY);
        return new Outcome(real, schedule, r, ms);
    }

    private Farm planningFarm(double safetyMargin) {
        if (safetyMargin == 0) {
            return farm;
        }
        try {
            return new Farm(farm.params().withOxygenThreshold(farm.params().oxygenThresholdMgL() + safetyMargin),
                    WeatherYear.load(WeatherYear.DEFAULT_FILE));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void addRow(String name, Outcome o) {
        table.addRow(new Object[] {name, String.format("%.0f", o.result().costVnd()),
                String.format("%.2f", o.result().gridKwh()),
                String.format("%.0f", o.result().totalMinutesBelow()), String.format("%.1f", o.ms())});
    }

    private void show(Outcome o) {
        ModelParams p = farm.params();
        int tanks = o.model().tanks();
        chart.clear();
        List<TimelineChart.Series> oxygen = new ArrayList<>();
        for (int i = 0; i < tanks; i++) {
            oxygen.add(new TimelineChart.Series("bể " + (i + 1), o.result().oxygenEndOfSlot()[i],
                    TimelineChart.PALETTE[i % TimelineChart.PALETTE.length]));
        }
        chart.addLine("Oxy (mg/L)", 3, 9, p.oxygenThresholdMgL(), oxygen);
        String[] rows = new String[tanks];
        boolean[][] on = new boolean[tanks][];
        for (int i = 0; i < tanks; i++) {
            rows[i] = "máy sục " + (i + 1);
            on[i] = o.plan().tank(i).aeratorOn();
        }
        chart.addOnOff("Bật/tắt", rows, on, new Color(0x1f77b4));
        chart.addLine("Pin (kWh)", 0, o.model().batteryCapacityKwh(), o.model().batteryReserveKwh(),
                List.of(new TimelineChart.Series("pin chung", o.result().batteryEndOfSlot(), new Color(0x2ca02c))));
        double[] price = new double[o.model().slots()];
        double[] solar = new double[o.model().slots()];
        for (int t = 0; t < price.length; t++) {
            price[t] = o.model().priceVndPerKwh(t);
            solar[t] = o.model().solarKwh(t);
        }
        chart.addLine("Giá điện (đ/kWh)", 0, 4000, Double.NaN,
                List.of(new TimelineChart.Series("giá EVN", price, new Color(0xd62728))));
        chart.addLine("Mặt trời (kWh/khung)", 0, Math.max(0.1, Arrays.stream(solar).max().orElse(1)), Double.NaN,
                List.of(new TimelineChart.Series("điện mặt trời", solar, new Color(0xff7f0e))));
        status.setText(String.format("Đường đứt nét: ngưỡng oxy %.1f mg/L và mức pin dự phòng. "
                + "Oxy vẽ từ mô phỏng liên tục, không phải mô hình rời rạc.", p.oxygenThresholdMgL()));
    }

    private LocalDate parseDate() {
        try {
            LocalDate d = LocalDate.parse(date.getText().trim());
            if (d.getYear() != 2024) {
                throw new DateTimeParseException("year", d.toString(), 0);
            }
            return d;
        } catch (DateTimeParseException e) {
            JOptionPane.showMessageDialog(this, "Nhập ngày năm 2024 dạng yyyy-mm-dd (dữ liệu thời tiết chỉ có năm 2024).");
            return null;
        }
    }
}
