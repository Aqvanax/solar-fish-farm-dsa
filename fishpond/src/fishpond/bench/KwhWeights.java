package fishpond.bench;

import fishpond.f1.EnergyStep;
import fishpond.f1.TankDayModel;

/**
 * The same tank-day with a different edge weight: grid kWh instead of money
 * (money only breaks ties). The planner itself is unchanged; only the weight of an
 * edge in the state graph differs.
 */
record KwhWeights(TankDayModel day, double kwhWeight) implements TankDayModel {

    @Override
    public EnergyStep energyStep(int slot, double batteryKwh, boolean aeratorOn) {
        EnergyStep e = day.energyStep(slot, batteryKwh, aeratorOn);
        return new EnergyStep(e.nextBatteryKwh(), e.gridKwh(), e.gridKwh() * kwhWeight + e.costVnd());
    }

    @Override
    public int slots() {
        return day.slots();
    }

    @Override
    public double slotHours() {
        return day.slotHours();
    }

    @Override
    public int oxygenLevels() {
        return day.oxygenLevels();
    }

    @Override
    public double oxygenMgL(int level) {
        return day.oxygenMgL(level);
    }

    @Override
    public int initialOxygenLevel() {
        return day.initialOxygenLevel();
    }

    @Override
    public double oxygenThresholdMgL() {
        return day.oxygenThresholdMgL();
    }

    @Override
    public boolean belowThreshold(int level) {
        return day.belowThreshold(level);
    }

    @Override
    public int nextOxygenLevel(int slot, int level, boolean aeratorOn) {
        return day.nextOxygenLevel(slot, level, aeratorOn);
    }

    @Override
    public double batteryCapacityKwh() {
        return day.batteryCapacityKwh();
    }

    @Override
    public double batteryReserveKwh() {
        return day.batteryReserveKwh();
    }

    @Override
    public double initialBatteryKwh() {
        return day.initialBatteryKwh();
    }

    @Override
    public double priceVndPerKwh(int slot) {
        return day.priceVndPerKwh(slot);
    }
}
