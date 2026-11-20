package fishpond.f1;

/**
 * CORE — written by the student (plan: 29/11).
 *
 * <p>Greedy (b): slot by slot, serve tanks in order of urgency with a priority
 * queue. Urgency of a tank = slots left before its oxygen reaches the
 * threshold if its aerator stays off. The rule for how many aerators to run in
 * a slot is part of the design.
 */
public final class UrgencyGreedy implements MultiTankScheduler {

    @Override
    public FarmSchedule plan(FarmDayModel model) {
        throw new UnsupportedOperationException("TODO(student): UrgencyGreedy.plan");
    }
}
