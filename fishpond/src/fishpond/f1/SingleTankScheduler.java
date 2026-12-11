package fishpond.f1;

/**
 * Plans one tank for one day.
 *
 * <p>Objective, compared in this order:
 * <ol>
 *   <li>fewest slots whose END oxygen level is below the threshold
 *       ({@link TankDayModel#belowThreshold}) — zero when the day is feasible;</li>
 *   <li>then the lowest total grid cost, with the battery following
 *       {@link TankDayModel#energyStep} slot by slot from the initial battery.</li>
 * </ol>
 * fishpond.sim.DiscreteScorer computes exactly this score for any schedule.
 *
 * <p>Contract type (Claude). Implementations: {@link SingleTankDijkstra} (student),
 * the slot-order DP,
 * always-on and threshold baselines (Claude).
 */
public interface SingleTankScheduler {

    TankSchedule plan(TankDayModel model);
}
