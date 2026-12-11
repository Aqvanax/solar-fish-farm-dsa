package fishpond.bench;

import fishpond.baseline.AlwaysOnScheduler;
import fishpond.baseline.PerTankFarmScheduler;
import fishpond.baseline.SingleTankDp;
import fishpond.baseline.ThresholdScheduler;
import fishpond.f1.ExactFarmDp;
import fishpond.f1.FarmDayModel;
import fishpond.f1.FarmSchedule;
import fishpond.f1.MultiTankScheduler;
import fishpond.f1.SequentialScheduler;
import fishpond.f1.SingleTankDijkstra;
import fishpond.f1.UrgencyGreedy;
import fishpond.sim.DiscreteScore;
import fishpond.sim.DiscreteScorer;
import fishpond.sim.DiscretizedFarmDayModel;
import fishpond.sim.DiscretizedTankDayModel;
import fishpond.sim.Farm;
import fishpond.sim.FarmDayResult;
import fishpond.sim.FarmEvaluator;
import fishpond.sim.ModelParams;
import fishpond.sim.TruncatedFarmDayModel;
import fishpond.sim.WeatherYear;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** F1 experiments: battery grid, farm schedulers vs safety margin, exact (c) as answer key, tank order. */
final class F1Experiments {

    static final LocalDate SUNNY = LocalDate.of(2024, 4, 8);
    static final LocalDate RAINY = LocalDate.of(2024, 12, 10);
    private static final double START_OXYGEN = 6.5;
    private static final double START_BATTERY = 6.0;
    /** Cost differences below this are floating-point noise, not a worse plan. */
    private static final double ROUNDING_VND = 1e-6;

    private final Farm farm;
    private final List<LocalDate> dates = new ArrayList<>();

    F1Experiments(Farm farm) {
        this.farm = farm;
        for (int month = 1; month <= 12; month++) {
            dates.add(LocalDate.of(2024, month, 15));
        }
    }

    Table batteryLevels() {
        Table t = new Table("F1.1 Single-tank Dijkstra: battery levels versus cost and time",
                "Tank 1, battery 2 kWh at dawn. Cost on the discrete model (VND/day).",
                "date", "battery_levels", "states_per_slot", "cost_vnd", "p50_ms", "p95_ms");
        for (LocalDate date : List.of(SUNNY, RAINY)) {
            DiscretizedTankDayModel m = DiscretizedTankDayModel.standard(farm, farm.tankDay(date, 1),
                    START_OXYGEN, 2.0);
            for (int levels : new int[] {26, 51, 101, 201, 401}) {
                var r = Timer.time(2, 10, () -> DiscreteScorer.score(m, new SingleTankDijkstra(levels).plan(m)));
                t.row(date, levels, levels * m.oxygenLevels(), r.value().costVnd(), r.p50Ms(), r.p95Ms());
            }
        }
        return t;
    }

    Table farmSchedulers() throws IOException {
        Table t = new Table("F1.2 Four tanks: schedulers versus safety margin",
                "12 days (15th of each month of 2024), each day independent, battery at dawn " + START_BATTERY
                        + " kWh. Planned with threshold 5 + margin; scored by the continuous simulation against the real 5 mg/L."
                        + " Minutes below the threshold summed over the 4 tanks.",
                "margin_mgL", "scheduler", "mean_cost_vnd_per_day", "mean_grid_kwh", "mean_min_below",
                "max_min_below", "p50_ms");
        FarmEvaluator evaluator = new FarmEvaluator(farm);
        for (double margin : new double[] {0.0, 0.5, 0.75}) {
            Farm planning = new Farm(ModelParams.defaults().withOxygenThreshold(
                    farm.params().oxygenThresholdMgL() + margin), WeatherYear.load(WeatherYear.DEFAULT_FILE));
            for (Map.Entry<String, MultiTankScheduler> s : schedulers().entrySet()) {
                farmRow(t, evaluator, planning, margin, s.getKey(), s.getValue());
            }
        }
        return t;
    }

    private void farmRow(Table t, FarmEvaluator evaluator, Farm planning, double margin, String name,
            MultiTankScheduler scheduler) {
        double cost = 0;
        double grid = 0;
        double below = 0;
        double worst = 0;
        double[] ms = new double[dates.size()];
        double[] oxygen = new double[farm.params().tankCount()];
        Arrays.fill(oxygen, START_OXYGEN);
        for (int d = 0; d < dates.size(); d++) {
            DiscretizedFarmDayModel plan = DiscretizedFarmDayModel.standard(planning, dates.get(d),
                    START_OXYGEN, START_BATTERY);
            DiscretizedFarmDayModel real = DiscretizedFarmDayModel.standard(farm, dates.get(d),
                    START_OXYGEN, START_BATTERY);
            var r = Timer.time(0, 1, () -> scheduler.plan(plan));
            ms[d] = r.p50Ms();
            FarmDayResult res = evaluator.evaluate(real, r.value(), oxygen, START_BATTERY);
            cost += res.costVnd();
            grid += res.gridKwh();
            below += res.totalMinutesBelow();
            worst = Math.max(worst, res.totalMinutesBelow());
        }
        Arrays.sort(ms);
        int n = dates.size();
        t.row(margin, name, cost / n, grid / n, below / n, worst, ms[n / 2]);
    }

    private static Map<String, MultiTankScheduler> schedulers() {
        Map<String, MultiTankScheduler> s = new LinkedHashMap<>();
        s.put("always-on", new PerTankFarmScheduler(new AlwaysOnScheduler()));
        s.put("threshold(+0.5)", new PerTankFarmScheduler(new ThresholdScheduler(0.5)));
        s.put("(b) greedy", new UrgencyGreedy());
        s.put("(a) sequential", new SequentialScheduler());
        s.put("(a) sequential, slot-order DP", new SequentialScheduler(new SingleTankDp(), null));
        return s;
    }

    Table exactAnswerKey() {
        Table t = new Table("F1.3 Exact DP (c) as the answer key for (a) and (b), small size",
                "Window of 24 slots (6 hours), 13 oxygen levels, (c) with 10 battery levels, battery 3 kWh at the start."
                        + " Extra = cost - cost of (c); gap = extra / cost of (c), left empty when (c) costs 0;"
                        + " on the discrete model.",
                "date", "window_start_slot", "scheduler", "slots_below", "cost_vnd", "extra_vnd", "gap_vs_exact_pct",
                "ms");
        for (LocalDate date : List.of(SUNNY, RAINY)) {
            DiscretizedFarmDayModel day = smallFarm(date);
            for (int start : new int[] {0, 24, 48, 64}) {
                FarmDayModel m = new TruncatedFarmDayModel(day, start, 24, startLevels(day), 3.0);
                var exact = Timer.time(0, 1, () -> DiscreteScorer.score(m, new ExactFarmDp(10).plan(m)));
                exactRow(t, date, start, "(c) exact", exact, exact.value());
                exactRow(t, date, start, "(a) sequential",
                        Timer.time(0, 3, () -> DiscreteScorer.score(m, new SequentialScheduler().plan(m))),
                        exact.value());
                exactRow(t, date, start, "(b) greedy",
                        Timer.time(0, 3, () -> DiscreteScorer.score(m, new UrgencyGreedy().plan(m))),
                        exact.value());
            }
        }
        return t;
    }

    private static void exactRow(Table t, LocalDate date, int start, String name,
            Timer.Result<DiscreteScore> r, DiscreteScore exact) {
        double diff = r.value().costVnd() - exact.costVnd();
        double extra = Math.abs(diff) < ROUNDING_VND ? 0 : diff; // no "-0.000" from summing in another order
        // A percentage of 0 VND is undefined; printing 0 % there hid real extra cost.
        Object gap = exact.costVnd() > 0 ? (Object) (extra / exact.costVnd() * 100) : extra > 0 ? "" : (Object) 0.0;
        t.row(date, start, name, r.value().slotsBelow(), r.value().costVnd(), extra, gap, r.p50Ms());
    }

    Table exactScaling() {
        Table t = new Table("F1.4 Exact DP (c): time versus window length",
                "Same setup as F1.3, sunny day, starting 16:00. States per slot = B·D^N = 10·13^4.",
                "slots", "states_per_slot", "states_total", "ms");
        DiscretizedFarmDayModel day = smallFarm(SUNNY);
        ExactFarmDp exact = new ExactFarmDp(10);
        for (int slots : new int[] {4, 8, 16, 24, 32}) {
            FarmDayModel m = new TruncatedFarmDayModel(day, 64, slots, startLevels(day), 3.0);
            var r = Timer.time(0, 1, () -> exact.plan(m));
            long perSlot = exact.statesPerSlot(m);
            t.row(slots, perSlot, perSlot * slots, r.p50Ms());
        }
        return t;
    }

    Table tankOrders() {
        Table t = new Table("F1.5 Sequential scheduling (a): all 24 tank orders",
                "Full day, 37 oxygen levels. The \"most urgent first\" rule versus the best and worst order; discrete cost.",
                "date", "urgency_order", "urgency_cost", "best_order", "best_cost", "worst_cost", "greedy_cost");
        for (LocalDate date : List.of(SUNNY, RAINY)) {
            DiscretizedFarmDayModel m = DiscretizedFarmDayModel.standard(farm, date, START_OXYGEN, START_BATTERY);
            double urgency = DiscreteScorer.score(m, new SequentialScheduler().plan(m)).costVnd();
            double best = Double.MAX_VALUE;
            double worst = 0;
            String bestOrder = "";
            for (int[] order : permutations(m.tanks())) {
                FarmSchedule s = new SequentialScheduler(new SingleTankDijkstra(), order).plan(m);
                double c = DiscreteScorer.score(m, s).costVnd();
                if (c < best) {
                    best = c;
                    bestOrder = Arrays.toString(order).replace(",", "");
                }
                worst = Math.max(worst, c);
            }
            double greedy = DiscreteScorer.score(m, new UrgencyGreedy().plan(m)).costVnd();
            t.row(date, "urgency", urgency, bestOrder, best, worst, greedy);
        }
        return t;
    }

    private DiscretizedFarmDayModel smallFarm(LocalDate date) {
        double[] o = new double[farm.params().tankCount()];
        Arrays.fill(o, START_OXYGEN);
        return new DiscretizedFarmDayModel(farm, date, 13, 0.0, 9.0, o, START_BATTERY);
    }

    private static int[] startLevels(FarmDayModel m) {
        int[] l = new int[m.tanks()];
        for (int i = 0; i < m.tanks(); i++) {
            l[i] = m.initialOxygenLevel(i);
        }
        return l;
    }

    private static List<int[]> permutations(int n) {
        List<int[]> out = new ArrayList<>();
        permute(new int[n], new boolean[n], 0, out);
        return out;
    }

    private static void permute(int[] cur, boolean[] used, int k, List<int[]> out) {
        if (k == cur.length) {
            out.add(cur.clone());
            return;
        }
        for (int i = 0; i < cur.length; i++) {
            if (!used[i]) {
                used[i] = true;
                cur[k] = i;
                permute(cur, used, k + 1, out);
                used[i] = false;
            }
        }
    }
}
