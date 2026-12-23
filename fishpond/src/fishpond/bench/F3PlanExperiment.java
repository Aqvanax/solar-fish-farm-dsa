package fishpond.bench;

import fishpond.baseline.AlwaysOnScheduler;
import fishpond.baseline.PerTankFarmScheduler;
import fishpond.baseline.ThresholdScheduler;
import fishpond.f1.MultiTankScheduler;
import fishpond.f1.SequentialScheduler;
import fishpond.f1.TankSchedule;
import fishpond.f1.UrgencyGreedy;
import fishpond.f3.Alert;
import fishpond.f3.TankMonitor;
import fishpond.sim.DiscretizedFarmDayModel;
import fishpond.sim.DiscretizedTankDayModel;
import fishpond.sim.Farm;
import fishpond.sim.SensorStream;
import fishpond.sim.TankDay;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** F3.5: the same alarm on each of the four F1 plans, every tank, two test days, two failure times. */
final class F3PlanExperiment {

    private static final double START_OXYGEN = 6.5;
    /** Start battery of the single-tank model; the monitor only uses its oxygen part. */
    private static final double TANK_START_BATTERY = 2.0;
    private static final double FARM_START_BATTERY = 6.0;
    private static final double SENSOR_ERROR = 0.03;
    private static final int MINUTES_PER_SLOT = 15;
    private static final int FAULT_SEED = 1;
    private static final int NO_FAULT_SEEDS = 20;
    private static final int[] FAILS_AT = {0, 600};
    private static final int NEVER = -1;

    private final Farm farm;

    F3PlanExperiment(Farm farm) {
        this.farm = farm;
    }

    /** Minutes of the day; NEVER if the event does not happen. */
    private record Result(int planOnAt, int belowAt, int alarmAt, boolean namedFailure) {
        int lead() {
            return belowAt - alarmAt;
        }

        int delay() {
            return alarmAt - planOnAt;
        }
    }

    Table alarmOnEveryPlan() {
        Table t = new Table("F3.5 The same alarm on each F1 plan",
                "4 tanks x 2 test days x aerator failure at 00:00 or 10:00 = 16 runs per plan, no safety margin,"
                        + " sensor error ±3 %, noise seed " + FAULT_SEED + ". late = alarm after the oxygen fell below"
                        + " the threshold. lead = minutes from the alarm to that moment (negative = late)."
                        + " delay = minutes from the first time the plan needs the broken aerator to the alarm."
                        + " false_alarms = plan or level alarms in 4 tanks x 2 days x " + NO_FAULT_SEEDS
                        + " seeds without a fault.",
                "plan", "runs", "named_failure", "late", "min_lead", "max_lead", "min_delay", "max_delay",
                "false_alarms");
        schedulers().forEach((name, scheduler) -> addPlan(t, name, scheduler));
        return t;
    }

    private static Map<String, MultiTankScheduler> schedulers() {
        Map<String, MultiTankScheduler> s = new LinkedHashMap<>();
        s.put("Always on", new PerTankFarmScheduler(new AlwaysOnScheduler()));
        s.put("Simple threshold", new PerTankFarmScheduler(new ThresholdScheduler(0.5)));
        s.put("Greedy, all tanks", new UrgencyGreedy());
        s.put("Dijkstra per tank", new SequentialScheduler());
        return s;
    }

    private void addPlan(Table t, String name, MultiTankScheduler scheduler) {
        List<Result> results = new ArrayList<>();
        int falseAlarms = 0;
        for (LocalDate date : List.of(F1Experiments.SUNNY, F1Experiments.RAINY)) {
            boolean[][] on = scheduler.plan(DiscretizedFarmDayModel.standard(farm, date, START_OXYGEN,
                    FARM_START_BATTERY)).on();
            for (int tank = 0; tank < on.length; tank++) {
                TankSchedule plan = new TankSchedule(on[tank]);
                for (int fail : FAILS_AT) {
                    results.add(failure(date, tank, plan, fail));
                }
                for (int seed = 1; seed <= NO_FAULT_SEEDS; seed++) {
                    falseAlarms += alerts(date, tank, plan, SensorStream.Faults.none(), seed).size();
                }
            }
        }
        t.row(name, results.size(), results.stream().filter(Result::namedFailure).count(),
                results.stream().filter(r -> r.lead() < 0).count(),
                results.stream().mapToInt(Result::lead).min().orElseThrow(),
                results.stream().mapToInt(Result::lead).max().orElseThrow(),
                results.stream().mapToInt(Result::delay).min().orElseThrow(),
                results.stream().mapToInt(Result::delay).max().orElseThrow(), falseAlarms);
    }

    private Result failure(LocalDate date, int tank, TankSchedule plan, int fail) {
        SensorStream.Faults faults = new SensorStream.Faults(fail, -1, 0, 0, 0);
        TankDay day = farm.tankDay(date, tank);
        double[] truth = SensorStream.generate(farm, day, plan, START_OXYGEN, faults, SENSOR_ERROR, FAULT_SEED).truth();
        double threshold = model(day).oxygenThresholdMgL();
        int planOn = NEVER;
        int below = NEVER;
        for (int min = fail; min < SensorStream.MINUTES_PER_DAY; min++) {
            planOn = planOn == NEVER && plan.on(min / MINUTES_PER_SLOT) ? min : planOn;
            below = below == NEVER && truth[min] < threshold ? min : below;
        }
        Alert first = alerts(date, tank, plan, faults, FAULT_SEED).stream().filter(a -> a.minute() >= fail)
                .findFirst().orElse(null);
        if (first == null || planOn == NEVER || below == NEVER) {
            throw new IllegalStateException("no alarm, no planned run or no low oxygen: tank " + (tank + 1)
                    + ", " + date + ", failure at minute " + fail);
        }
        return new Result(planOn, below, first.minute(), first.kind() == Alert.Kind.AERATOR_FAILED);
    }

    private List<Alert> alerts(LocalDate date, int tank, TankSchedule plan, SensorStream.Faults faults, int seed) {
        TankDay day = farm.tankDay(date, tank);
        SensorStream.Trace tr = SensorStream.generate(farm, day, plan, START_OXYGEN, faults, SENSOR_ERROR, seed);
        TankMonitor monitor = new TankMonitor(tank, model(day), TankMonitor.Settings.defaults());
        List<Alert> alerts = new ArrayList<>();
        for (int min = 0; min < SensorStream.MINUTES_PER_DAY; min++) {
            monitor.update(min, tr.reading()[min], tr.expected()[min], tr.aeratorPowerKw()[min],
                    plan.on(min / MINUTES_PER_SLOT)).ifPresent(alerts::add);
        }
        return alerts;
    }

    private DiscretizedTankDayModel model(TankDay day) {
        return DiscretizedTankDayModel.standard(farm, day, START_OXYGEN, TANK_START_BATTERY);
    }
}
