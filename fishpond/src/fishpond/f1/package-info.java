/**
 * F1 — aerator + feeder scheduling.
 *
 * <p>CORE (student): {@link fishpond.f1.SingleTankDijkstra} (until 04/12 a
 * slot-order DP, now fishpond.baseline.SingleTankDp) and, from 29/11, the
 * urgency-ordered greedy for several tanks sharing one battery (its interface
 * comes with the multi-tank model, by 27/11).
 *
 * <p>Contract types (Claude): {@link fishpond.f1.TankDayModel},
 * {@link fishpond.f1.TankSchedule}, {@link fishpond.f1.SingleTankScheduler},
 * {@link fishpond.f1.EnergyStep}.
 */
package fishpond.f1;
