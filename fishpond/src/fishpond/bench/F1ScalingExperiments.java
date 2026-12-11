package fishpond.bench;

import fishpond.baseline.AlwaysOnScheduler;
import fishpond.baseline.PerTankFarmScheduler;
import fishpond.baseline.ThresholdScheduler;
import fishpond.f1.MultiTankScheduler;
import fishpond.f1.SequentialScheduler;
import fishpond.f1.SingleTankDijkstra;
import fishpond.f1.TankSchedule;
import fishpond.f1.UrgencyGreedy;
import fishpond.sim.DiscreteScore;
import fishpond.sim.DiscreteScorer;
import fishpond.sim.DiscretizedFarmDayModel;
import fishpond.sim.DiscretizedTankDayModel;
import fishpond.sim.Farm;
import fishpond.sim.FarmDayResult;
import fishpond.sim.FarmEvaluator;
import fishpond.sim.ModelParams;
import fishpond.sim.WeatherYear;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** F1 experiments added 28/11: farm size N = 4..20, and the same planner with kWh instead of money as edge weight. */
final class F1ScalingExperiments {

    private static final int[] TANKS = {4, 8, 12, 16, 20};
    private static final double START_OXYGEN = 6.5;
    /** Battery at dawn per tank: 6 kWh for 4 tanks, as in F1.2. */
    private static final double START_BATTERY_PER_TANK = 1.5;
    /** One tank's share at dawn, as in F1.1. */
    private static final double TANK_START_BATTERY = 2.0;
    /** Recommended margin from F1.2: none, the discrete model rounds oxygen down. */
    private static final double PLANNING_MARGIN = 0.0;
    /** Battery levels (c) would use, as in F1.3. */
    private static final int EXACT_BATTERY_LEVELS = 10;
    /** kWh first: 1e-6 kWh outweighs any money difference the planner can tell apart (COST_EPS = 1e-6). */
    private static final double KWH_WEIGHT = 1e6;

    private final Farm farm;
    private final WeatherYear weather;
    private final List<LocalDate> dates = new ArrayList<>();

    F1ScalingExperiments(Farm farm, WeatherYear weather) {
        this.farm = farm;
        this.weather = weather;
        for (int month = 1; month <= 12; month++) {
            dates.add(LocalDate.of(2024, month, 15));
        }
    }

    Table tankScaling() {
        Table t = new Table("F1.6 Number of tanks N: running time and safety",
                "Farm scaled from 4 tanks (battery and panels grow with N). 12 days (15th of each month), planned with"
                        + " margin " + PLANNING_MARGIN + " mg/L, scored by the continuous simulation. Cost and minutes below"
                        + " the threshold are per ONE tank per day, so different N compare. exact_states_per_slot"
                        + " = states per slot that (c) would need (" + EXACT_BATTERY_LEVELS
                        + " battery levels x 37^N oxygen levels).",
                "tanks", "scheduler", "p50_ms", "max_ms", "cost_vnd_per_tank_day", "min_below_per_tank_day",
                "exact_states_per_slot");
        for (int n : TANKS) {
            Farm real = new Farm(ModelParams.defaults().scaledTo(n), weather);
            Farm planning = real.withPlanningMargin(PLANNING_MARGIN);
            FarmEvaluator evaluator = new FarmEvaluator(real);
            double battery = START_BATTERY_PER_TANK * n;
            for (Map.Entry<String, MultiTankScheduler> s : schedulers().entrySet()) {
                double cost = 0;
                double below = 0;
                double[] ms = new double[dates.size()];
                String exactStates = "";
                for (int d = 0; d < dates.size(); d++) {
                    DiscretizedFarmDayModel plan = DiscretizedFarmDayModel.standard(planning, dates.get(d),
                            START_OXYGEN, battery);
                    DiscretizedFarmDayModel truth = DiscretizedFarmDayModel.standard(real, dates.get(d),
                            START_OXYGEN, battery);
                    exactStates = String.format(Locale.ROOT, "%.1e",
                            EXACT_BATTERY_LEVELS * Math.pow(plan.oxygenLevels(), n));
                    var r = Timer.time(1, 1, () -> s.getValue().plan(plan));
                    ms[d] = r.p50Ms();
                    double[] oxygen = new double[n];
                    Arrays.fill(oxygen, START_OXYGEN);
                    FarmDayResult res = evaluator.evaluate(truth, r.value(), oxygen, battery);
                    cost += res.costVnd();
                    below += res.totalMinutesBelow();
                }
                Arrays.sort(ms);
                double tankDays = (double) n * dates.size();
                t.row(n, s.getKey(), ms[ms.length / 2], ms[ms.length - 1], cost / tankDays, below / tankDays,
                        exactStates);
            }
        }
        return t;
    }

    private static Map<String, MultiTankScheduler> schedulers() {
        Map<String, MultiTankScheduler> s = new LinkedHashMap<>();
        s.put("always-on", new PerTankFarmScheduler(new AlwaysOnScheduler()));
        s.put("threshold(+0.5)", new PerTankFarmScheduler(new ThresholdScheduler(0.5)));
        s.put("(b) greedy", new UrgencyGreedy());
        s.put("(a) sequential", new SequentialScheduler());
        return s;
    }

    Table moneyVsKwh() {
        Table t = new Table("F1.7 One shortest path, two edge weights: money (VND) or grid energy (kWh)",
                "Single-tank Dijkstra (201 battery levels), summed over 4 tanks, mean per day. Money weight = kWh x EVN price of the"
                        + " slot; kWh weight = kWh (ties broken by money). Both plans scored on the same discrete"
                        + " model. changed_tank_days = tank-days where the two plans differ. Configuration 2 forces grid"
                        + " purchases (rainy week, empty battery at dawn) to see whether the weight changes the plan.",
                "config", "days", "money_plan_vnd", "money_plan_kwh", "kwh_plan_vnd", "kwh_plan_kwh",
                "changed_tank_days");
        List<LocalDate> rainyWeek = new ArrayList<>();
        for (int d = 9; d <= 15; d++) {
            rainyWeek.add(LocalDate.of(2024, 12, d));
        }
        weightRow(t, "15th of each month, battery 2 kWh", dates, TANK_START_BATTERY);
        weightRow(t, "rainy week 9-15/12, battery empty", rainyWeek, 0.0);
        return t;
    }

    private void weightRow(Table t, String config, List<LocalDate> days, double startBattery) {
        SingleTankDijkstra dijkstra = new SingleTankDijkstra();
        double[] total = new double[5];
        for (LocalDate date : days) {
            for (int i = 0; i < farm.params().tankCount(); i++) {
                DiscretizedTankDayModel m = DiscretizedTankDayModel.standard(farm, farm.tankDay(date, i),
                        START_OXYGEN, startBattery);
                TankSchedule byMoney = dijkstra.plan(m);
                TankSchedule byKwh = dijkstra.plan(new KwhWeights(m, KWH_WEIGHT));
                DiscreteScore money = DiscreteScorer.score(m, byMoney);
                DiscreteScore kwh = DiscreteScorer.score(m, byKwh);
                total[0] += money.costVnd();
                total[1] += money.gridKwh();
                total[2] += kwh.costVnd();
                total[3] += kwh.gridKwh();
                total[4] += Arrays.equals(byMoney.aeratorOn(), byKwh.aeratorOn()) ? 0 : 1;
            }
        }
        int n = days.size();
        t.row(config, n, total[0] / n, total[1] / n, total[2] / n, total[3] / n,
                String.format(Locale.ROOT, "%.0f of %d", total[4], n * farm.params().tankCount()));
    }
}
