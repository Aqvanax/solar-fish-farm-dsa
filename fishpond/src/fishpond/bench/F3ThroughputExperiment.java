package fishpond.bench;

import fishpond.f1.SingleTankDijkstra;
import fishpond.f1.TankSchedule;
import fishpond.f3.TankMonitor;
import fishpond.sim.DiscretizedTankDayModel;
import fishpond.sim.Farm;
import fishpond.sim.SensorStream;
import fishpond.sim.TankDay;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** F3.3: a whole year of minute readings for every tank through the tier 1 + tier 3 monitor. */
final class F3ThroughputExperiment {

    private static final LocalDate FIRST_DAY = LocalDate.of(2024, 1, 1);
    /** 2024-01-01 .. 2024-12-30: every day still has the next day's weather for its last slots. */
    private static final int DAYS = 365;
    private static final double START_OXYGEN = 6.5;
    private static final double TANK_START_BATTERY = 2.0;
    private static final double PLANNING_MARGIN = 0.0;
    private static final double SENSOR_ACCURACY = 0.03;
    private static final int WARMUP_DAYS = 30;
    private static final int OVERHEAD_SAMPLES = 1_000_000;
    private static final double SECONDS_BETWEEN_READINGS = 60;

    private record TankRun(int tank, DiscretizedTankDayModel model, TankSchedule plan, SensorStream.Trace trace) {
    }

    private final Farm farm;

    F3ThroughputExperiment(Farm farm) {
        this.farm = farm;
    }

    Table throughput() {
        Table t = new Table("F3.3 All of 2024 x 4 tanks through the tier 1 + tier 3 monitor",
                "One reading per minute; one TankMonitor per tank-day (2 two-heap medians with window 15, 2 hysteresis,"
                        + " residual trend with window 60). Each update() timed with System.nanoTime;"
                        + " timer_overhead_us = one empty nanoTime pair (included in the columns). per_core_streams ="
                        + " sensor streams one CPU core keeps up with at one reading per 60 s.",
                "readings", "total_s", "readings_per_s", "mean_us", "p50_us", "p95_us", "p99_us", "max_us",
                "timer_overhead_us", "per_core_streams");
        List<TankRun> runs = prepare();
        replay(runs.subList(0, WARMUP_DAYS * farm.params().tankCount()), null);
        long[] ns = new long[runs.size() * SensorStream.MINUTES_PER_DAY];
        long start = System.nanoTime();
        replay(runs, ns);
        double totalS = (System.nanoTime() - start) / 1e9;
        Arrays.sort(ns);
        double meanUs = Arrays.stream(ns).average().orElse(0) / 1000;
        t.row(ns.length, totalS, ns.length / totalS, meanUs, pct(ns, 0.50), pct(ns, 0.95), pct(ns, 0.99),
                ns[ns.length - 1] / 1000.0, timerOverheadUs(), (long) (SECONDS_BETWEEN_READINGS * 1e6 / meanUs));
        return t;
    }

    /** Plans and sensor traces are built first, so only the monitor is timed. */
    private List<TankRun> prepare() {
        Farm planning = farm.withPlanningMargin(PLANNING_MARGIN);
        SingleTankDijkstra dijkstra = new SingleTankDijkstra();
        List<TankRun> runs = new ArrayList<>();
        for (int d = 0; d < DAYS; d++) {
            LocalDate date = FIRST_DAY.plusDays(d);
            for (int i = 0; i < farm.params().tankCount(); i++) {
                TankDay td = farm.tankDay(date, i);
                DiscretizedTankDayModel m = DiscretizedTankDayModel.standard(farm, td, START_OXYGEN,
                        TANK_START_BATTERY);
                TankSchedule plan = dijkstra.plan(DiscretizedTankDayModel.standard(planning, td, START_OXYGEN,
                        TANK_START_BATTERY));
                SensorStream.Trace trace = SensorStream.generate(farm, td, plan, START_OXYGEN,
                        SensorStream.Faults.none(), SENSOR_ACCURACY, (long) d * 31 + i);
                runs.add(new TankRun(i, m, plan, trace));
            }
        }
        return runs;
    }

    /** Feeds every minute; writes each update's nanoseconds into {@code ns} unless it is null (warm-up). */
    private static int replay(List<TankRun> runs, long[] ns) {
        int alerts = 0;
        int k = 0;
        int minutesPerSlot = SensorStream.MINUTES_PER_DAY / Farm.SLOTS_PER_DAY;
        for (TankRun r : runs) {
            TankMonitor monitor = new TankMonitor(r.tank(), r.model(), TankMonitor.Settings.defaults());
            SensorStream.Trace tr = r.trace();
            for (int min = 0; min < SensorStream.MINUTES_PER_DAY; min++) {
                long s = System.nanoTime();
                boolean raised = monitor.update(min, tr.reading()[min], tr.expected()[min], tr.aeratorPowerKw()[min],
                        r.plan().on(min / minutesPerSlot)).isPresent();
                long e = System.nanoTime();
                alerts += raised ? 1 : 0;
                if (ns != null) {
                    ns[k++] = e - s;
                }
            }
        }
        return alerts;
    }

    private static double pct(long[] sortedNs, double q) {
        int i = (int) Math.ceil(q * sortedNs.length) - 1;
        return sortedNs[Math.max(0, i)] / 1000.0;
    }

    private static double timerOverheadUs() {
        long[] ns = new long[OVERHEAD_SAMPLES];
        for (int i = 0; i < ns.length; i++) {
            long s = System.nanoTime();
            ns[i] = System.nanoTime() - s;
        }
        Arrays.sort(ns);
        return ns[ns.length / 2] / 1000.0;
    }
}
