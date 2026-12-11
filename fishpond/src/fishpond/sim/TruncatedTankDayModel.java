package fishpond.sim;

import fishpond.f1.EnergyStep;
import fishpond.f1.TankDayModel;

/**
 * A window of {@code length} consecutive slots of another model, starting at
 * {@code start}, with its own initial oxygen level and battery. Small windows
 * let brute force (2^T schedules) check Dijkstra.
 */
public final class TruncatedTankDayModel implements TankDayModel {

    private final TankDayModel base;
    private final int start;
    private final int length;
    private final int initialLevel;
    private final double initialBattery;

    public TruncatedTankDayModel(TankDayModel base, int start, int length, int initialLevel,
            double initialBatteryKwh) {
        if (start < 0 || length < 1 || start + length > base.slots()) {
            throw new IllegalArgumentException("window [" + start + ", " + (start + length)
                    + ") outside 0.." + base.slots());
        }
        this.base = base;
        this.start = start;
        this.length = length;
        this.initialLevel = initialLevel;
        this.initialBattery = initialBatteryKwh;
    }

    @Override
    public int slots() {
        return length;
    }

    @Override
    public double slotHours() {
        return base.slotHours();
    }

    @Override
    public int oxygenLevels() {
        return base.oxygenLevels();
    }

    @Override
    public double oxygenMgL(int level) {
        return base.oxygenMgL(level);
    }

    @Override
    public int initialOxygenLevel() {
        return initialLevel;
    }

    @Override
    public double oxygenThresholdMgL() {
        return base.oxygenThresholdMgL();
    }

    @Override
    public boolean belowThreshold(int level) {
        return base.belowThreshold(level);
    }

    @Override
    public int nextOxygenLevel(int slot, int level, boolean aeratorOn) {
        return base.nextOxygenLevel(start + slot, level, aeratorOn);
    }

    @Override
    public double batteryCapacityKwh() {
        return base.batteryCapacityKwh();
    }

    @Override
    public double batteryReserveKwh() {
        return base.batteryReserveKwh();
    }

    @Override
    public double initialBatteryKwh() {
        return initialBattery;
    }

    @Override
    public EnergyStep energyStep(int slot, double batteryKwh, boolean aeratorOn) {
        return base.energyStep(start + slot, batteryKwh, aeratorOn);
    }

    @Override
    public double priceVndPerKwh(int slot) {
        return base.priceVndPerKwh(start + slot);
    }
}
