package fishpond.baseline;

import fishpond.f1.SingleTankScheduler;
import fishpond.f1.TankDayModel;
import fishpond.f1.TankSchedule;

/**
 * Baseline: a plain controller with no look-ahead. In each slot it switches
 * the aerator on when oxygen is within {@code marginMgL} of the threshold, and
 * ignores price and solar entirely.
 */
public final class ThresholdScheduler implements SingleTankScheduler {

    private final double marginMgL;

    public ThresholdScheduler(double marginMgL) {
        if (marginMgL < 0) {
            throw new IllegalArgumentException("margin must be >= 0");
        }
        this.marginMgL = marginMgL;
    }

    @Override
    public TankSchedule plan(TankDayModel model) {
        boolean[] on = new boolean[model.slots()];
        int level = model.initialOxygenLevel();
        double switchOnBelow = model.oxygenThresholdMgL() + marginMgL;
        for (int t = 0; t < model.slots(); t++) {
            on[t] = model.oxygenMgL(level) <= switchOnBelow;
            level = model.nextOxygenLevel(t, level, on[t]);
        }
        return new TankSchedule(on);
    }
}
