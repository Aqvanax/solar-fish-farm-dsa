package fishpond.f1;

/**
 * What one slot does to the battery and the grid bill.
 *
 * <p>Contract type (Claude).
 */
public record EnergyStep(double nextBatteryKwh, double gridKwh, double costVnd) {
}
