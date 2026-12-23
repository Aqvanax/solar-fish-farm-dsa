/**
 * F1 — aerator + feeder scheduling.
 *
 * <p>CORE (student): {@link fishpond.f1.SingleTankDijkstra} (until 04/12 a
 * DAG shortest path in slot order, now fishpond.baseline.SingleTankDp), and
 * for several tanks sharing one battery {@link fishpond.f1.UrgencyGreedy} and
 * {@link fishpond.f1.SequentialScheduler}.
 *
 * <p>Contract types (Claude): {@link fishpond.f1.TankDayModel},
 * {@link fishpond.f1.TankSchedule}, {@link fishpond.f1.SingleTankScheduler},
 * {@link fishpond.f1.EnergyStep}.
 */
package fishpond.f1;
