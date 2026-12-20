package fishpond.bench;

import fishpond.f1.MultiTankScheduler;
import fishpond.f1.SequentialScheduler;
import fishpond.f1.UrgencyGreedy;
import java.util.function.Supplier;
import fishpond.sim.DiscretizedFarmDayModel;
import fishpond.sim.Farm;
import fishpond.sim.FarmDayResult;
import fishpond.sim.FarmEvaluator;
import fishpond.sim.RollingHorizon;
import java.time.LocalDate;
import java.util.Arrays;

/**
 * F1.8: the planners so far knew the day's real weather. Plan instead on the
 * persistence forecast (yesterday's weather), once at 00:00 (open loop) or
 * again before every slot from the measured state (rolling horizon), and
 * score on the real weather over the whole year.
 */
final class F1RollingExperiment {

    /** 2024-01-02 .. 2024-12-29: every day has a yesterday and the next day's weather. */
    private static final LocalDate FIRST_DAY = LocalDate.of(2024, 1, 2);
    private static final LocalDate LAST_DAY = LocalDate.of(2024, 12, 29);
    private static final double START_OXYGEN = 6.5;
    private static final double START_BATTERY = 6.0;

    private final Farm farm;
    private final Farm yesterday;

    F1RollingExperiment(Farm farm) {
        this.farm = farm;
        this.yesterday = farm.persistenceForecast();
    }

    Table rolling() {
        Table t = new Table("F1.8 Forecast error: open loop versus rolling horizon",
                "Greedy (b), 4 tanks, every day of 2024 from 01-02 to 12-29, each day from oxygen " + START_OXYGEN
                        + " mg/L and battery " + START_BATTERY + " kWh. Forecast = the weather the plan sees: the day's"
                        + " own (known) or the day before (persistence). Open loop plans once at 00:00; rolling"
                        + " re-plans the rest of the day before every slot from the measured oxygen and battery."
                        + " Scored by the continuous simulation on the real weather. day_ms = planning plus"
                        + " simulation of one day (median).",
                "loop", "forecast", "margin_mgL", "days", "mean_cost_vnd_per_day", "mean_grid_kwh",
                "mean_min_below", "days_with_dip", "worst_day_min", "day_ms");
        row(t, UrgencyGreedy::new, false, false, 0.0);
        row(t, UrgencyGreedy::new, false, true, 0.0);
        row(t, UrgencyGreedy::new, true, true, 0.0);
        row(t, UrgencyGreedy::new, true, true, 0.25);
        row(t, UrgencyGreedy::new, true, false, 0.0);
        return t;
    }

    /** Same replay with the sequential (per-tank Dijkstra) planner (a), on yesterday's weather. */
    Table rollingSequential() {
        Table t = new Table("F1.10 Forecast error with the sequential Dijkstra planner",
                "Sequential (a), same setup as F1.8: 4 tanks, 2024-01-02 to 12-29, forecast = the day before.",
                "loop", "forecast", "margin_mgL", "days", "mean_cost_vnd_per_day", "mean_grid_kwh",
                "mean_min_below", "days_with_dip", "worst_day_min", "day_ms");
        row(t, SequentialScheduler::new, false, true, 0.0);
        row(t, SequentialScheduler::new, true, true, 0.0);
        row(t, SequentialScheduler::new, true, true, 0.25);
        return t;
    }

    private void row(Table t, Supplier<MultiTankScheduler> scheduler, boolean rolling, boolean persistence, double margin) {
        Farm planning = (persistence ? yesterday : farm).withPlanningMargin(margin);
        FarmEvaluator evaluator = new FarmEvaluator(farm);
        int n = farm.params().tankCount();
        double[] oxygen = new double[n];
        Arrays.fill(oxygen, START_OXYGEN);
        double cost = 0;
        double grid = 0;
        double below = 0;
        double worst = 0;
        int dips = 0;
        int days = 0;
        double[] ms = new double[(int) (LAST_DAY.toEpochDay() - FIRST_DAY.toEpochDay()) + 1];
        for (LocalDate d = FIRST_DAY; !d.isAfter(LAST_DAY); d = d.plusDays(1)) {
            DiscretizedFarmDayModel real = DiscretizedFarmDayModel.standard(farm, d, START_OXYGEN, START_BATTERY);
            DiscretizedFarmDayModel seen = DiscretizedFarmDayModel.standard(planning, d, START_OXYGEN,
                    START_BATTERY);
            long start = System.nanoTime();
            FarmDayResult r = rolling
                    ? evaluator.evaluate(real, new RollingHorizon(seen, scheduler.get()), oxygen,
                            START_BATTERY)
                    : evaluator.evaluate(real, scheduler.get().plan(seen), oxygen, START_BATTERY);
            ms[days] = (System.nanoTime() - start) / 1e6;
            cost += r.costVnd();
            grid += r.gridKwh();
            below += r.totalMinutesBelow();
            worst = Math.max(worst, r.totalMinutesBelow());
            dips += r.totalMinutesBelow() > 0 ? 1 : 0;
            days++;
        }
        Arrays.sort(ms, 0, days);
        t.row(rolling ? "rolling" : "open", persistence ? "yesterday" : "known", margin, days, cost / days,
                grid / days, below / days, dips, worst, ms[days / 2]);
    }
}
