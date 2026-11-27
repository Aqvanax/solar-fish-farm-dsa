package fishpond.sim;

import fishpond.f1.EnergyStep;
import fishpond.f1.FarmDayModel;

/**
 * A window of {@code length} consecutive slots of a farm model, starting at
 * {@code start}, with its own initial oxygen levels and battery. Small windows
 * let the exact joint DP (c) run and act as the answer key for (a) and (b).
 */
public final class TruncatedFarmDayModel implements FarmDayModel {

    private final FarmDayModel base;
    private final int start;
    private final int length;
    private final int[] initialLevels;
    private final double initialBattery;

    public TruncatedFarmDayModel(FarmDayModel base, int start, int length, int[] initialLevels,
            double initialBatteryKwh) {
        if (start < 0 || length < 1 || start + length > base.slots()) {
            throw new IllegalArgumentException("window [" + start + ", " + (start + length)
                    + ") outside 0.." + base.slots());
        }
        if (initialLevels.length != base.tanks()) {
            throw new IllegalArgumentException("need one initial level per tank (" + base.tanks() + ")");
        }
        this.base = base;
        this.start = start;
        this.length = length;
        this.initialLevels = initialLevels.clone();
        this.initialBattery = initialBatteryKwh;
    }

    @Override
    public int tanks() {
        return base.tanks();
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
    public int initialOxygenLevel(int tank) {
        return initialLevels[tank];
    }

    @Override
    public boolean belowThreshold(int level) {
        return base.belowThreshold(level);
    }

    @Override
    public int nextOxygenLevel(int tank, int slot, int level, boolean aeratorOn) {
        return base.nextOxygenLevel(tank, start + slot, level, aeratorOn);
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
    public EnergyStep energyStep(int slot, double batteryKwh, int aeratorsOn) {
        return base.energyStep(start + slot, batteryKwh, aeratorsOn);
    }

    @Override
    public double solarKwh(int slot) {
        return base.solarKwh(start + slot);
    }

    @Override
    public double aeratorKwhPerSlot() {
        return base.aeratorKwhPerSlot();
    }

    @Override
    public double priceVndPerKwh(int slot) {
        return base.priceVndPerKwh(start + slot);
    }
}
