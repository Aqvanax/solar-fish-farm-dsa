package fishpond.f1;

/**
 * Plans one tank for one day.
 *
 * <p>Contract type (Claude). Implementations: {@link SingleTankDp} (student),
 * always-on and threshold baselines (Claude).
 */
public interface SingleTankScheduler {

    TankSchedule plan(TankDayModel model);
}
