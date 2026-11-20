package fishpond.f1;

/**
 * All tanks for one day, sharing ONE battery and one solar array. Same fixed
 * rules as {@link TankDayModel} (fixed meal times, fixed battery rule); the
 * decision per slot is which aerators run.
 *
 * <p>Contract type (Claude). Implementation: fishpond.sim.DiscretizedFarmDayModel.
 */
public interface FarmDayModel {

    int tanks();

    int slots();

    double slotHours();

    /** Oxygen levels are the same grid for every tank. */
    int oxygenLevels();

    double oxygenMgL(int level);

    int initialOxygenLevel(int tank);

    boolean belowThreshold(int level);

    /** Oxygen level of {@code tank} at the end of {@code slot}. */
    int nextOxygenLevel(int tank, int slot, int level, boolean aeratorOn);

    double batteryCapacityKwh();

    double batteryReserveKwh();

    double initialBatteryKwh();

    /** Battery and grid effect of one slot with {@code aeratorsOn} aerators running. */
    EnergyStep energyStep(int slot, double batteryKwh, int aeratorsOn);

    /** Solar energy of the whole farm during {@code slot}, kWh. */
    double solarKwh(int slot);

    /** Energy one aerator uses in one slot, kWh. */
    double aeratorKwhPerSlot();

    double priceVndPerKwh(int slot);
}
