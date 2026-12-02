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
import fishpond.sim.RollingHorizon;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

/**
 * F1 tab: pick a day, a scheduler, the weather it plans on and a safety
 * margin; see each tank's aerator on/off, oxygen (continuous simulation),
 * shared battery and grid price, and a table comparing every scheduler on the
 * same day. The day is always scored on its real weather.
 */
@SuppressWarnings("serial") // Swing panels are never serialised here.
final class SchedulePanel extends JPanel {

    private static final double START_OXYGEN = 6.5;
    private static final double START_BATTERY = 6.0;
    private static final String[] WEATHER = {"Real day (known)", "Yesterday's, planned once at 00:00",
            "Yesterday's, re-planned every 15 min"};

    private final Farm farm;
    private final JTextField date = new JTextField("2024-04-08", 9);
    private final JComboBox<String> scheduler;
    private final JComboBox<String> weather = new JComboBox<>(WEATHER);
    private final JComboBox<Double> margin = new JComboBox<>(new Double[] {0.0, 0.25, 0.5, 0.75});
    private final TimelineChart chart = new TimelineChart();
    private final DefaultTableModel table = new DefaultTableModel(new String[] {
            "Scheduler", "Cost (VND)", "Grid (kWh)", "Min below", "Time (ms)"}, 0);
    private final JLabel status = new JLabel(" ");

    SchedulePanel(Farm farm) {
        super(new BorderLayout(6, 6));
        this.farm = farm;
        this.scheduler = new JComboBox<>(schedulers().keySet().toArray(String[]::new));
        scheduler.setSelectedItem("(b) urgency greedy");
        margin.setSelectedItem(0.0);

        JButton run = new JButton("Run");
        run.addActionListener(e -> run());
        JButton compare = new JButton("Compare all");
        compare.addActionListener(e -> compare());
        JPanel controls = Forms.controls(Forms.form("Day (2024):", date, "Scheduler:", scheduler,
                "Plans on weather:", weather, "Safety margin (mg/L):", margin), Forms.row(run, compare));

        JTable results = new JTable(table);
        Forms.widenFirstColumn(results, 190);
        JScrollPane tableScroll = new JScrollPane(results);
        tableScroll.setColumnHeaderView(results.getTableHeader());
        tableScroll.setPreferredSize(new Dimension(560, 120));
        JPanel south = new JPanel(new BorderLayout());
        south.add(tableScroll, BorderLayout.CENTER);
        south.add(status, BorderLayout.SOUTH);

        add(controls, BorderLayout.NORTH);
        add(new JScrollPane(chart), BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);
    }

    static Map<String, MultiTankScheduler> schedulers() {
        Map<String, MultiTankScheduler> s = new LinkedHashMap<>();
        s.put("Always on", new PerTankFarmScheduler(new AlwaysOnScheduler()));
        s.put("On below threshold +0.5", new PerTankFarmScheduler(new ThresholdScheduler(0.5)));
        s.put("(b) urgency greedy", new UrgencyGreedy());
        s.put("(a) sequential DP", new SequentialScheduler());
        return s;
    }

    void run() {
        LocalDate day = parseDate();
        if (day == null) {
            return;
        }
        String name = (String) scheduler.getSelectedItem();
        Outcome o = evaluate(day, schedulers().get(name), weather.getSelectedIndex(),
                (Double) margin.getSelectedItem());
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
            Outcome o = evaluate(day, e.getValue(), weather.getSelectedIndex(), m);
            addRow(e.getKey(), o);
            if (e.getKey().equals(scheduler.getSelectedItem())) {
                show(o);
            }
        }
    }

    private record Outcome(DiscretizedFarmDayModel model, FarmSchedule plan, FarmDayResult result, double ms) {
    }

    /**
     * {@code weatherMode} indexes WEATHER. Re-planning runs the scheduler before
     * every slot from the simulated oxygen and battery, so its time (ms) covers
     * all those calls plus the simulation.
     */
    private Outcome evaluate(LocalDate day, MultiTankScheduler s, int weatherMode, double safetyMargin) {
        Farm seen = weatherMode == 0 ? farm : farm.persistenceForecast();
        DiscretizedFarmDayModel plan = DiscretizedFarmDayModel.standard(seen.withPlanningMargin(safetyMargin), day,
                START_OXYGEN, START_BATTERY);
        DiscretizedFarmDayModel real = DiscretizedFarmDayModel.standard(farm, day, START_OXYGEN, START_BATTERY);
        double[] oxygen = new double[farm.params().tankCount()];
        Arrays.fill(oxygen, START_OXYGEN);
        FarmEvaluator evaluator = new FarmEvaluator(farm);
        long start = System.nanoTime();
        if (weatherMode < 2) {
            FarmSchedule schedule = s.plan(plan);
            double ms = (System.nanoTime() - start) / 1e6;
            return new Outcome(real, schedule, evaluator.evaluate(real, schedule, oxygen, START_BATTERY), ms);
        }
        boolean[][] ran = new boolean[real.tanks()][real.slots()];
        RollingHorizon rolling = new RollingHorizon(plan, s);
        FarmDayResult r = evaluator.evaluate(real, (slot, o, b) -> {
            boolean[] on = rolling.decide(slot, o, b);
            for (int i = 0; i < on.length; i++) {
                ran[i][slot] = on[i];
            }
            return on;
        }, oxygen, START_BATTERY);
        double ms = (System.nanoTime() - start) / 1e6;
        return new Outcome(real, new FarmSchedule(ran), r, ms);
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
            oxygen.add(new TimelineChart.Series("tank " + (i + 1), o.result().oxygenEndOfSlot()[i],
                    TimelineChart.PALETTE[i % TimelineChart.PALETTE.length]));
        }
        chart.addLine("Oxygen (mg/L)", 3, 9, p.oxygenThresholdMgL(), oxygen);
        String[] rows = new String[tanks];
        boolean[][] on = new boolean[tanks][];
        for (int i = 0; i < tanks; i++) {
            rows[i] = "aerator " + (i + 1);
            on[i] = o.plan().tank(i).aeratorOn();
        }
        chart.addOnOff("On/off", rows, on, new Color(0x1f77b4));
        chart.addLine("Battery (kWh)", 0, o.model().batteryCapacityKwh(), o.model().batteryReserveKwh(),
                List.of(new TimelineChart.Series("shared", o.result().batteryEndOfSlot(), new Color(0x2ca02c))));
        double[] price = new double[o.model().slots()];
        double[] solar = new double[o.model().slots()];
        for (int t = 0; t < price.length; t++) {
            price[t] = o.model().priceVndPerKwh(t);
            solar[t] = o.model().solarKwh(t);
        }
        chart.addLine("Price (VND/kWh)", 0, 4000, Double.NaN,
                List.of(new TimelineChart.Series("EVN tariff", price, new Color(0xd62728))));
        chart.addLine("Solar (kWh/slot)", 0, Math.max(0.1, Arrays.stream(solar).max().orElse(1)), Double.NaN,
                List.of(new TimelineChart.Series("solar", solar, new Color(0xff7f0e))));
        status.setText(Forms.wrap(String.format("Dashed lines: oxygen threshold %.1f mg/L and battery reserve. "
                + "Oxygen comes from the continuous simulation, not the discrete model.", p.oxygenThresholdMgL()),
                440));
    }

    /** Yesterday's weather does not exist for the first day of the file. */
    private LocalDate parseDate() {
        LocalDate first = weather.getSelectedIndex() == 0 ? Forms.FIRST_DAY : Forms.FIRST_DAY.plusDays(1);
        return Forms.day(this, date, first, Forms.LAST_DAY);
    }
}
