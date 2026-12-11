package fishpond.baseline;

import fishpond.f1.SingleTankScheduler;
import fishpond.f1.TankDayModel;
import fishpond.f1.TankSchedule;
import fishpond.sim.DiscreteScore;
import fishpond.sim.DiscreteScorer;

/**
 * Answer key for small windows: tries all 2^T on/off schedules and keeps the
 * best by {@link DiscreteScore}. The battery is followed exactly (no rounding),
 * so a planner that rounds the battery may come out slightly worse.
 */
public final class BruteForceSingleTank implements SingleTankScheduler {

    public static final int MAX_SLOTS = 22;

    @Override
    public TankSchedule plan(TankDayModel model) {
        int n = model.slots();
        if (n > MAX_SLOTS) {
            throw new IllegalArgumentException("brute force needs <= " + MAX_SLOTS + " slots, got " + n);
        }
        TankSchedule best = null;
        DiscreteScore bestScore = null;
        for (long mask = 0; mask < (1L << n); mask++) {
            boolean[] on = new boolean[n];
            for (int t = 0; t < n; t++) {
                on[t] = (mask >> t & 1) == 1;
            }
            TankSchedule s = new TankSchedule(on);
            DiscreteScore score = DiscreteScorer.score(model, s);
            if (bestScore == null || score.compareTo(bestScore) < 0) {
                best = s;
                bestScore = score;
            }
        }
        return best;
    }
}
