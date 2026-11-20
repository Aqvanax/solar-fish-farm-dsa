package fishpond.f1;

/**
 * CORE — written by the student (plan: design 25/11, code 26/11 – 28/11).
 *
 * <p>DP over the state DAG (slot, battery level, oxygen level): shortest path
 * where an edge weight is the grid cost of that slot. Includes schedule
 * reconstruction, a fixed tie-break rule, and the infeasible case
 * (minimise minutes below threshold first, then cost).
 */
public final class SingleTankDp implements SingleTankScheduler {

    @Override
    public TankSchedule plan(TankDayModel model) {
        throw new UnsupportedOperationException("TODO(student): SingleTankDp.plan");
    }
}
