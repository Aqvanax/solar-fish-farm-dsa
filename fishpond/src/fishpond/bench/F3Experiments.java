package fishpond.bench;

import fishpond.baseline.RescanExtremes;
import fishpond.baseline.SlidingTrend;
import fishpond.baseline.SortedWindowMedian;
import fishpond.f1.SequentialScheduler;
import fishpond.f1.TankSchedule;
import fishpond.f3.MonotonicDequeExtremes;
import fishpond.f3.SlidingExtremes;
import fishpond.f3.SlidingMedian;
import fishpond.f3.TankMonitor;
import fishpond.f3.TwoHeapMedian;
import fishpond.sim.DiscretizedFarmDayModel;
import fishpond.sim.DiscretizedTankDayModel;
import fishpond.sim.Farm;
import fishpond.sim.SensorStream;
import fishpond.sim.TankDay;
import java.time.LocalDate;
import java.util.Random;
import java.util.function.IntFunction;

/** F3 experiments: data structures vs rescan baselines, and the three alarm tiers on injected faults. */
final class F3Experiments {

    private static final int STREAM = 100_000;
    private static final int TREND_HORIZON_MIN = 60;

    private final Farm farm;

    /** Index of tank 2, the tank that also fails in the GUI demo. */
    private static final int FAULTY_TANK = 1;
    /** Shared battery at dawn, as in the F1 experiments. */
    private static final double FARM_START_BATTERY = 6.0;

    F3Experiments(Farm farm) {
        this.farm = farm;
    }

    Table structures() {
        Table t = new Table("F3.1 Tier 1 data structures versus rescanning",
                STREAM + " random readings, mean time per reading (microseconds)."
                        + " One day of minute readings = window 1440.",
                "window", "deque_us", "rescan_us", "two_heap_us", "sorted_us");
        double[] data = new Random(1).doubles(STREAM, 3, 9).toArray();
        for (int w : new int[] {15, 60, 240, 1440}) {
            t.row(w, extremesUs(data, MonotonicDequeExtremes::new, w), extremesUs(data, RescanExtremes::new, w),
                    medianUs(data, TwoHeapMedian::new, w), medianUs(data, SortedWindowMedian::new, w));
        }
        return t;
    }

    private static double extremesUs(double[] data, IntFunction<SlidingExtremes> make, int w) {
        var r = Timer.time(1, 3, () -> {
            SlidingExtremes s = make.apply(w);
            double sink = 0;
            for (double x : data) {
                s.add(x);
                sink += s.max() - s.min();
            }
            return sink;
        });
        return r.p50Ms() * 1000 / data.length;
    }

    private static double medianUs(double[] data, IntFunction<SlidingMedian> make, int w) {
        var r = Timer.time(1, 3, () -> {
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

    Table alarmTiers() {
        Table t = new Table("F3.2 The three alarm tiers on injected faults",
                "Tank 2 of 4, plan (a) sequential Dijkstra on the shared battery, with safety margin plan_margin, sensor error ±3 %, one noise seed (seed 1)."
                        + " Tier 2 raises when the 30-minute trend line reaches the threshold within " + TREND_HORIZON_MIN
                        + " minutes. Columns *_at = first minute of the day at or after the fault start (-1 = never)."
                        + " lead = truth_below_at - tier3_at (sensor drift: fish not at risk, n/a)."
                        + " *_false = alarms raised over a whole fault-free day.",
                "plan_margin", "date", "scenario", "fault_at", "truth_below_at", "tier1_at", "tier2_at", "tier3_at", "tier3_kind",
                "tier3_lead_min", "tier2_false", "tier3_false");
        for (double margin : new double[] {0.0, 0.5}) {
            for (LocalDate date : new LocalDate[] {F1Experiments.SUNNY, F1Experiments.RAINY}) {
                scenario(t, margin, date, "no fault", SensorStream.Faults.none());
                scenario(t, margin, date, "aerator fails 00:00", new SensorStream.Faults(0, -1, 0, 0, 0));
                scenario(t, margin, date, "aerator fails 10:00", new SensorStream.Faults(600, -1, 0, 0, 0));
                scenario(t, margin, date, "sensor drift 0.5/h from 05:00",
                        new SensorStream.Faults(-1, 300, 0.5, 0, 0));
                scenario(t, margin, date, "spikes + 2% dropouts", new SensorStream.Faults(-1, -1, 0, 45, 0.02));
            }
        }
        return t;
    }

    private void scenario(Table t, double margin, LocalDate date, String name, SensorStream.Faults faults) {
        TankDay day = farm.tankDay(date, FAULTY_TANK);
        DiscretizedTankDayModel m = DiscretizedTankDayModel.standard(farm, day, 6.5, 2.0);
        TankSchedule plan = new TankSchedule(new SequentialScheduler().plan(DiscretizedFarmDayModel.standard(
                farm.withPlanningMargin(margin), date, 6.5, FARM_START_BATTERY)).on()[FAULTY_TANK]);
        SensorStream.Trace tr = SensorStream.generate(farm, day, plan, 6.5, faults, 0.03, 1);
        TankMonitor monitor = new TankMonitor(FAULTY_TANK, m, TankMonitor.Settings.defaults());
        SlidingTrend trend = new SlidingTrend(30);
        double threshold = m.oxygenThresholdMgL();
        int faultStart = Math.max(0, Math.max(faults.aeratorFailsAtMinute(), faults.driftStartsAtMinute()));
        boolean sensorFault = faults.driftStartsAtMinute() >= 0;
        int below = -1;
        int tier1 = -1;
        int tier2 = -1;
        int tier3 = -1;
        String kind = "-";
        int tier2Raises = 0;
        int tier3Raises = 0;
        boolean tier2On = false;
        for (int min = 0; min < SensorStream.MINUTES_PER_DAY; min++) {
            double x = tr.reading()[min];
            if (below < 0 && min >= faultStart && tr.truth()[min] < threshold) {
                below = min;
            }
            var alert = monitor.update(min, x, tr.expected()[min], tr.aeratorPowerKw()[min], plan.on(min / 15));
            if (alert.isPresent() && alert.get().tier() == 3) {
                tier3Raises++;
                if (tier3 < 0) {
                    tier3 = min;
                    kind = alert.get().kind().name();
                }
            }
            if (tier1 < 0 && min >= faultStart && monitor.tier1Alarm()) {
                tier1 = min;
            }
            if (!Double.isNaN(x)) {
                trend.add(x);
            }
            boolean warn = trend.size() >= 30 && trend.readingsUntil(threshold) <= TREND_HORIZON_MIN;
            if (warn && !tier2On) {
                tier2Raises++;
                tier2 = tier2 < 0 && min >= faultStart ? min : tier2;
            }
            tier2On = warn;
        }
        boolean clean = faults.equals(SensorStream.Faults.none())
                || (faults.aeratorFailsAtMinute() < 0 && faults.driftStartsAtMinute() < 0);
        Object lead = sensorFault ? "n/a" : tier3 >= 0 && below >= 0 ? below - tier3 : "-";
        t.row(margin, date, name, faultStart, below, tier1, tier2, tier3, kind, lead,
                clean ? tier2Raises : "-", clean ? tier3Raises : "-");
    }
}
