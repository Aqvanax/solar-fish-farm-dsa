package fishpond.bench;

import fishpond.baseline.SingleTankDp;
import fishpond.baseline.FordFulkersonDfs;
import fishpond.baseline.SyntheticPumpJobs;
import fishpond.baseline.TreeMedian;
import fishpond.f1.SingleTankDijkstra;
import fishpond.f2.EdmondsKarp;
import fishpond.f2.MaxFlowPumpScheduler;
import fishpond.f3.SlidingMedian;
import fishpond.f3.TwoHeapMedian;
import fishpond.sim.DiscreteScore;
import fishpond.sim.DiscreteScorer;
import fishpond.sim.DiscretizedTankDayModel;
import fishpond.sim.Farm;
import fishpond.sim.PumpWorkload;
import fishpond.sim.WeatherYear;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.IntFunction;

/**
 * Method choice: each core algorithm against its alternative on the same
 * input. F1 Dijkstra vs relaxing in slot order (and the Bellman–Ford
 * operation count); Edmonds–Karp (BFS paths) vs Ford–Fulkerson
 * with DFS paths; two heaps with lazy deletion vs two balanced BSTs.
 */
final class MethodChoiceExperiments {

    private static final double START_OXYGEN = 6.5;
    private static final double TANK_START_BATTERY = 2.0;
    private static final int STREAM = 100_000;

    private final Farm farm;
    private final WeatherYear weather;

    MethodChoiceExperiments(Farm farm, WeatherYear weather) {
        this.farm = farm;
        this.weather = weather;
    }

    Table dagVersusDijkstra() {
        Table t = new Table("F1.9 Single-tank Dijkstra versus relaxing in slot order (DP) on the same state graph",
                "12 days (15th of each month of 2024) x 4 tanks, battery " + TANK_START_BATTERY + " kWh at dawn."
                        + " vertices = (T+1) x states per slot; edges = 2 per state per slot. Dijkstra stops at the"
                        + " first end-of-day vertex it pops; reachable = states the slot-order DP relaxes. bellman_ford_relaxations = vertices x edges (V-1 passes"
                        + " over E edges, counted, not run). Times = median and max over the tank-days.",
                "battery_levels", "tank_days", "same_score", "max_cost_diff_vnd", "vertices", "edges",
                "reachable_mean", "dijkstra_settled_mean", "dijkstra_settled_max", "dijkstra_pushes_mean", "bellman_ford_relaxations", "dp_p50_ms",
                "dijkstra_p50_ms", "dp_max_ms", "dijkstra_max_ms");
        for (int levels : new int[] {51, 201}) {
            int same = 0;
            double maxDiff = 0;
            long settled = 0;
            int settledMax = 0;
            long pushes = 0;
            long reachable = 0;
            List<Double> dpMs = new ArrayList<>();
            List<Double> dijkstraMs = new ArrayList<>();
            DiscretizedTankDayModel any = null;
            for (int month = 1; month <= 12; month++) {
                for (int tank = 0; tank < farm.params().tankCount(); tank++) {
                    DiscretizedTankDayModel m = DiscretizedTankDayModel.standard(farm,
                            farm.tankDay(LocalDate.of(2024, month, 15), tank), START_OXYGEN, TANK_START_BATTERY);
                    any = m;
                    SingleTankDijkstra dijkstra = new SingleTankDijkstra(levels);
                    SingleTankDp dpPlanner = new SingleTankDp(levels);
                    var a = Timer.time(1, 3, () -> DiscreteScorer.score(m, dpPlanner.plan(m)));
                    var b = Timer.time(1, 3, () -> DiscreteScorer.score(m, dijkstra.plan(m)));
                    DiscreteScore dp = a.value();
                    DiscreteScore dk = b.value();
                    if (dp.compareTo(dk) == 0) {
                        same++;
                    }
                    maxDiff = Math.max(maxDiff, Math.abs(dp.costVnd() - dk.costVnd()));
                    settled += dijkstra.settled();
                    settledMax = Math.max(settledMax, dijkstra.settled());
                    pushes += dijkstra.pushes();
                    reachable += dpPlanner.reached();
                    dpMs.add(a.p50Ms());
                    dijkstraMs.add(b.p50Ms());
                }
            }
            int days = dpMs.size();
            long states = (long) any.oxygenLevels() * levels;
            long vertices = (any.slots() + 1) * states;
            long edges = 2L * any.slots() * states;
            t.row(levels, days, same, maxDiff, vertices, edges, (double) reachable / days, (double) settled / days, settledMax,
                    (double) pushes / days, vertices * edges, median(dpMs), median(dijkstraMs), max(dpMs),
                    max(dijkstraMs));
        }
        return t;
    }

    Table bfsVersusDfsPaths() {
        Table t = new Table("F2.4 Augmenting paths by BFS (Edmonds–Karp) versus DFS (plain Ford–Fulkerson)",
                "Same pump network and residual graph; only the path search differs. Rows 'random' = the F2.3"
                        + " instances (slots = 2 x jobs, windows of 8, at most 3 pumps per slot, seed 7);"
                        + " row 'farm' = 20 tanks x 7 days of F2.1.",
                "instance", "jobs", "max_flow", "bfs_paths", "dfs_paths", "bfs_p50_ms", "dfs_p50_ms");
        for (int jobs : new int[] {100, 200, 400, 800, 1600}) {
            flowRow(t, "random", SyntheticPumpJobs.generate(jobs, 2 * jobs, 8, 3, 7));
        }
        flowRow(t, "farm", PumpWorkload.scaledFarm(weather, 20, F1Experiments.SUNNY, 7, true));
        return t;
    }

    private static void flowRow(Table t, String name, SyntheticPumpJobs.Instance in) {
        EdmondsKarp[] bfs = new EdmondsKarp[1];
        FordFulkersonDfs[] dfs = new FordFulkersonDfs[1];
        var a = Timer.time(1, 3, () -> new MaxFlowPumpScheduler(n -> bfs[0] = new EdmondsKarp(n))
                .schedule(in.jobs(), in.freeCapacity()).freeSlotsUsed());
        var b = Timer.time(1, 3, () -> new MaxFlowPumpScheduler(n -> dfs[0] = new FordFulkersonDfs(n))
                .schedule(in.jobs(), in.freeCapacity()).freeSlotsUsed());
        if (!a.value().equals(b.value())) {
            throw new IllegalStateException("BFS and DFS max flows differ: " + a.value() + " vs " + b.value());
        }
        t.row(name, in.jobs().size(), a.value(), bfs[0].augmentations(), dfs[0].augmentations(), a.p50Ms(),
                b.p50Ms());
    }

    Table heapsVersusTrees() {
        Table t = new Table("F3.4 Sliding median: two heaps with lazy deletion versus two balanced BSTs",
                STREAM + " random readings, mean time per reading (microseconds), both run here side by side."
                        + " Trees = java.util.TreeMap (red-black), which deletes a leaving value at once.",
                "window", "two_heap_us", "tree_us");
        double[] data = new Random(1).doubles(STREAM, 3, 9).toArray();
        for (int w : new int[] {15, 60, 240, 1440}) {
            t.row(w, medianUs(data, TwoHeapMedian::new, w), medianUs(data, TreeMedian::new, w));
        }
        return t;
    }

    private static double medianUs(double[] data, IntFunction<SlidingMedian> make, int w) {
        var r = Timer.time(1, 5, () -> {
            SlidingMedian s = make.apply(w);
            double sink = 0;
            for (double x : data) {
                s.add(x);
                sink += s.median();
            }
            return sink;
        });
        return r.p50Ms() * 1000 / data.length;
    }

    private static double max(List<Double> xs) {
        return xs.stream().mapToDouble(Double::doubleValue).max().orElse(0);
    }

    private static double median(List<Double> xs) {
        double[] a = xs.stream().mapToDouble(Double::doubleValue).toArray();
        Arrays.sort(a);
        return a[a.length / 2];
    }
}
