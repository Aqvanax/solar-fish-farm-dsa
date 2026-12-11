package fishpond.f1;

/**
 * Plans all tanks for one day with one shared battery. Same objective as
 * {@link SingleTankScheduler}, summed over tanks: fewest below-threshold
 * (tank, slot) pairs first, then lowest grid cost.
 *
 * <p>Contract type (Claude). Implementations: {@link UrgencyGreedy}
 * (student), sequential (a) and exact small-size joint DP (c), baselines (Claude).
 */
public interface MultiTankScheduler {

    FarmSchedule plan(FarmDayModel model);
}
