package fishpond.bench;

import fishpond.baseline.FixedHoursScheduler;
import fishpond.baseline.SyntheticPumpJobs;
import fishpond.f2.EdfScheduler;
import fishpond.f2.MaxFlowPumpScheduler;
import fishpond.f2.PumpJob;
import fishpond.f2.PumpScheduler;
import fishpond.sim.PumpWorkload;
import fishpond.sim.WeatherYear;
import java.util.List;

/** F2 experiments: real deferrable jobs at farm sizes 4..20, EDF counterexamples, scaling. */
final class F2Experiments {

    private final WeatherYear weather;

    F2Experiments(WeatherYear weather) {
        this.weather = weather;
    }

    Table realFarms() {
        Table t = new Table("F2.1 Deferrable jobs on real weather: N tanks x 7 days",
                "Sunny week from 2024-04-08. A free slot = solar that would be wasted because the battery is full"
                        + " (after the F1 urgency-greedy aerator plan). Numbers = free pump-slot runs.",
                "tanks", "jobs", "slots_needed", "free_pump_slots", "fixed_hours", "edf", "max_flow",
                "edf_ms", "max_flow_ms");
        for (int tanks : new int[] {4, 8, 12, 16, 20}) {
            SyntheticPumpJobs.Instance in = PumpWorkload.scaledFarm(weather, tanks, F1Experiments.SUNNY, 7, true);
            int needed = in.jobs().stream().mapToInt(PumpJob::slotsNeeded).sum();
            var fixed = run(new FixedHoursScheduler(), in, 1);
            var edf = run(new EdfScheduler(), in, 5);
            var flow = run(new MaxFlowPumpScheduler(), in, 3);
            t.row(tanks, in.jobs().size(), needed, PumpWorkload.totalCapacity(in.freeCapacity()),
                    fixed.value(), edf.value(), flow.value(), edf.p50Ms(), flow.p50Ms());
        }
        return t;
    }

    Table edfCounterexamples() {
        Table t = new Table("F2.2 EDF versus max flow on random instances",
                "2000 random instances per row: 6 jobs, 12 slots, windows of at most 4 slots."
                        + " Theory: EDF is optimal when each slot runs at most 1 pump.",
                "max_pumps_per_slot", "instances", "edf_loses", "mean_loss_when_loses", "max_loss");
        for (int cap : new int[] {1, 2, 3}) {
            int loses = 0;
            int lossSum = 0;
            int maxLoss = 0;
            int n = 2000;
            for (long seed = 1; seed <= n; seed++) {
                SyntheticPumpJobs.Instance in = SyntheticPumpJobs.generate(6, 12, 4, cap, seed);
                int loss = new MaxFlowPumpScheduler().schedule(in.jobs(), in.freeCapacity()).freeSlotsUsed()
                        - new EdfScheduler().schedule(in.jobs(), in.freeCapacity()).freeSlotsUsed();
                if (loss > 0) {
                    loses++;
                    lossSum += loss;
                    maxLoss = Math.max(maxLoss, loss);
                }
            }
            t.row(cap, n, loses, loses == 0 ? 0.0 : (double) lossSum / loses, maxLoss);
        }
        return t;
    }

    Table scaling() {
        Table t = new Table("F2.3 Running time by size (random instances)",
                "Slots = 2 x jobs, windows of 8 slots, at most 3 pumps per slot. EDF O((J+T+R) log J);"
                        + " Edmonds–Karp O(V·E²) worst case.",
                "jobs", "slots", "edf_p50_ms", "max_flow_p50_ms", "edf_used", "max_flow_used");
        for (int jobs : new int[] {100, 200, 400, 800, 1600}) {
            SyntheticPumpJobs.Instance in = SyntheticPumpJobs.generate(jobs, 2 * jobs, 8, 3, 7);
            var edf = run(new EdfScheduler(), in, 5);
            var flow = run(new MaxFlowPumpScheduler(), in, 3);
            t.row(jobs, 2 * jobs, edf.p50Ms(), flow.p50Ms(), edf.value(), flow.value());
        }
        return t;
    }

    private static Timer.Result<Integer> run(PumpScheduler s, SyntheticPumpJobs.Instance in, int runs) {
        List<PumpJob> jobs = in.jobs();
        return Timer.time(1, runs, () -> s.schedule(jobs, in.freeCapacity()).freeSlotsUsed());
    }
}
