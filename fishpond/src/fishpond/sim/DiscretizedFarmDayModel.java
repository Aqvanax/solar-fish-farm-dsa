package fishpond.sim;

import fishpond.f1.EnergyStep;
import fishpond.f1.FarmDayModel;
import java.time.LocalDate;

/**
 * {@link FarmDayModel} built from one {@link DiscretizedTankDayModel} per tank
 * (for oxygen) and the farm-wide battery (for energy).
 */
public final class DiscretizedFarmDayModel implements FarmDayModel {

    private final DiscretizedTankDayModel[] tanks;
    private final TankDay[] days;
    private final EnergyModel energy;
    private final double aeratorKwhPerSlot;
    private final double initialBatteryKwh;

    public DiscretizedFarmDayModel(Farm farm, LocalDate date, int levels, double minMgL,
            double maxMgL, double[] initialOxygenMgL, double initialBatteryKwh) {
        int n = farm.params().tankCount();
        if (initialOxygenMgL.length != n) {
            throw new IllegalArgumentException("need one initial oxygen value per tank (" + n + ")");
        }
        this.tanks = new DiscretizedTankDayModel[n];
        this.days = new TankDay[n];
        for (int i = 0; i < n; i++) {
            days[i] = farm.tankDay(date, i);
            tanks[i] = new DiscretizedTankDayModel(farm, days[i], levels, minMgL, maxMgL,
                    initialOxygenMgL[i], 0.0);
        }
        this.energy = farm.farmEnergyModel();
        this.aeratorKwhPerSlot = farm.params().aeratorKw() * Farm.SLOT_HOURS;
        this.initialBatteryKwh = initialBatteryKwh;
    }

    /** Convenience: 37 levels over 0-9 mg/L, every tank starting at the same oxygen. */
    public static DiscretizedFarmDayModel standard(Farm farm, LocalDate date, double initialOxygenMgL,
            double initialBatteryKwh) {
        double[] o = new double[farm.params().tankCount()];
        java.util.Arrays.fill(o, initialOxygenMgL);
        return new DiscretizedFarmDayModel(farm, date, 37, 0.0, 9.0, o, initialBatteryKwh);
    }

    /** Highest oxygen level not above {@code mgL} (all tanks share one grid). */
    public int levelAtOrBelow(double mgL) {
        return tanks[0].levelAtOrBelow(mgL);
    }

    public TankDay tankDay(int tank) {
        return days[tank];
    }

    @Override
    public int tanks() {
        return tanks.length;
    }

    @Override
    public int slots() {
        return tanks[0].slots();
    }

    @Override
    public double slotHours() {
        return tanks[0].slotHours();
    }

    @Override
    public int oxygenLevels() {
        return tanks[0].oxygenLevels();
    }

    @Override
    public double oxygenMgL(int level) {
        return tanks[0].oxygenMgL(level);
    }

    @Override
    public int initialOxygenLevel(int tank) {
        return tanks[tank].initialOxygenLevel();
    }

    @Override
    public boolean belowThreshold(int level) {
        return tanks[0].belowThreshold(level);
    }

    @Override
    public int nextOxygenLevel(int tank, int slot, int level, boolean aeratorOn) {
        return tanks[tank].nextOxygenLevel(slot, level, aeratorOn);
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
    public EnergyStep energyStep(int slot, double batteryKwh, int aeratorsOn) {
        return energy.step(batteryKwh, solarKwh(slot), aeratorsOn * aeratorKwhPerSlot,
                priceVndPerKwh(slot));
    }

    @Override
    public double solarKwh(int slot) {
        double sum = 0;
        for (TankDay d : days) {
            sum += d.solarKwh()[slot];
        }
        return sum;
    }

    @Override
    public double aeratorKwhPerSlot() {
        return aeratorKwhPerSlot;
    }

    @Override
    public double priceVndPerKwh(int slot) {
        return days[0].priceVnd()[slot];
    }
}
