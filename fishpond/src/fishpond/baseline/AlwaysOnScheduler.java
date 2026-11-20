package fishpond.baseline;

import fishpond.f1.SingleTankScheduler;
import fishpond.f1.TankDayModel;
import fishpond.f1.TankSchedule;

/** Baseline: aerator on in every slot. */
public final class AlwaysOnScheduler implements SingleTankScheduler {

    @Override
    public TankSchedule plan(TankDayModel model) {
        return TankSchedule.alwaysOn(model.slots());
    }
}
