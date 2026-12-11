package fishpond.f1;

/**
 * One tank of a farm as a {@link TankDayModel}, with the other tanks' aerators
 * already fixed ({@code othersOn[slot]} of them run in each slot). The energy
 * is the whole farm's, so a shortest path on this view minimises the farm's total cost
 * given the others. Used by {@link SequentialScheduler}.
 */
public final class FarmTankView implements TankDayModel {

    private final FarmDayModel farm;
    private final int tank;
    private final int[] othersOn;

    public FarmTankView(FarmDayModel farm, int tank, int[] othersOn) {
        if (othersOn.length != farm.slots()) {
            throw new IllegalArgumentException("othersOn needs one count per slot");
        }
        this.farm = farm;
        this.tank = tank;
        this.othersOn = othersOn.clone();
    }

    @Override
    public int slots() {
        return farm.slots();
    }

    @Override
    public double slotHours() {
        return farm.slotHours();
    }

    @Override
    public int oxygenLevels() {
        return farm.oxygenLevels();
    }

    @Override
    public double oxygenMgL(int level) {
        return farm.oxygenMgL(level);
    }

    @Override
    public int initialOxygenLevel() {
        return farm.initialOxygenLevel(tank);
    }

    @Override
    public double oxygenThresholdMgL() {
        int level = 0;
        while (level < farm.oxygenLevels() - 1 && farm.belowThreshold(level)) {
            level++;
        }
        return farm.oxygenMgL(level);
    }

    @Override
    public boolean belowThreshold(int level) {
        return farm.belowThreshold(level);
    }

    @Override
    public int nextOxygenLevel(int slot, int level, boolean aeratorOn) {
        return farm.nextOxygenLevel(tank, slot, level, aeratorOn);
    }

    @Override
    public double batteryCapacityKwh() {
        return farm.batteryCapacityKwh();
    }

    @Override
    public double batteryReserveKwh() {
        return farm.batteryReserveKwh();
    }

    @Override
    public double initialBatteryKwh() {
        return farm.initialBatteryKwh();
    }

    @Override
    public EnergyStep energyStep(int slot, double batteryKwh, boolean aeratorOn) {
        return farm.energyStep(slot, batteryKwh, othersOn[slot] + (aeratorOn ? 1 : 0));
    }

    @Override
    public double priceVndPerKwh(int slot) {
        return farm.priceVndPerKwh(slot);
    }
}
