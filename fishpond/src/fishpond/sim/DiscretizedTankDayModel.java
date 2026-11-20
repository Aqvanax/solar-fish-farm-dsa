package fishpond.sim;

import fishpond.f1.EnergyStep;
import fishpond.f1.TankDayModel;

/**
 * {@link TankDayModel} built from a {@link TankDay}. Oxygen is cut into
 * {@code levels} equal steps over [minMgL, maxMgL]; a transition runs the
 * continuous equations for one slot from the level's value and rounds the
 * result to the nearest level. The rounding is the price of discretising:
 * coarse levels can make a slow change round back to the same level.
 */
public final class DiscretizedTankDayModel implements TankDayModel {

    private final TankDay day;
    private final ModelParams params;
    private final EnergyModel energy;
    private final double minMgL;
    private final double step;
    private final int levels;
    private final int initialLevel;
    private final double initialBatteryKwh;
    private final int[][][] next; // [slot][level][aerator 0/1]

    public DiscretizedTankDayModel(Farm farm, TankDay day, int levels, double minMgL, double maxMgL,
            double initialOxygenMgL, double initialBatteryKwh) {
        if (levels < 2 || maxMgL <= minMgL) {
            throw new IllegalArgumentException("need at least 2 levels over a non-empty range");
        }
        this.day = day;
        this.params = farm.params();
        this.energy = farm.tankEnergyModel();
        this.levels = levels;
        this.minMgL = minMgL;
        this.step = (maxMgL - minMgL) / (levels - 1);
        this.initialLevel = nearestLevel(initialOxygenMgL);
        this.initialBatteryKwh = initialBatteryKwh;
        this.next = buildTransitions(farm.physics());
    }

    /** Convenience: 37 levels over 0-9 mg/L (0.25 mg/L apart). */
    public static DiscretizedTankDayModel standard(Farm farm, TankDay day, double initialOxygenMgL,
            double initialBatteryKwh) {
        return new DiscretizedTankDayModel(farm, day, 37, 0.0, 9.0, initialOxygenMgL, initialBatteryKwh);
    }

    private int[][][] buildTransitions(TankPhysics physics) {
        int slots = day.slots();
        int[][][] table = new int[slots][levels][2];
        for (int t = 0; t < slots; t++) {
            for (int d = 0; d < levels; d++) {
                for (int a = 0; a < 2; a++) {
                    double o = SlotIntegrator.oxygenAfterSlot(physics, day, t, oxygenMgL(d), a == 1);
                    table[t][d][a] = nearestLevel(o);
                }
            }
        }
        return table;
    }

    private int nearestLevel(double mgL) {
        int level = (int) Math.round((mgL - minMgL) / step);
        return Math.max(0, Math.min(levels - 1, level));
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
        return levels;
    }

    @Override
    public double oxygenMgL(int level) {
        return minMgL + level * step;
    }

    @Override
    public int initialOxygenLevel() {
        return initialLevel;
    }

    @Override
    public double oxygenThresholdMgL() {
        return params.oxygenThresholdMgL();
    }

    @Override
    public boolean belowThreshold(int level) {
        return oxygenMgL(level) < params.oxygenThresholdMgL();
    }

    @Override
    public int nextOxygenLevel(int slot, int level, boolean aeratorOn) {
        return next[slot][level][aeratorOn ? 1 : 0];
    }

    @Override
    public double batteryCapacityKwh() {
        return energy.capacityKwh();
    }

    @Override
    public double batteryReserveKwh() {
        return energy.reserveKwh();
    }

    @Override
    public double initialBatteryKwh() {
        return initialBatteryKwh;
    }

    @Override
    public EnergyStep energyStep(int slot, double batteryKwh, boolean aeratorOn) {
        double load = aeratorOn ? params.aeratorKw() * day.slotHours() : 0.0;
        return energy.step(batteryKwh, day.solarKwh()[slot], load, day.priceVnd()[slot]);
    }

    @Override
    public double priceVndPerKwh(int slot) {
        return day.priceVnd()[slot];
    }
}
