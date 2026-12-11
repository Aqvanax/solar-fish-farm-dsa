package fishpond.f1;

/**
 * One tank, one day, already discretised for planning. Everything the planner needs
 * and nothing about how the numbers were produced.
 *
 * <p>Fixed rules baked into the model (not decisions):
 * <ul>
 *   <li>Meals happen at fixed times; their extra oxygen demand is already in
 *       {@link #nextOxygenLevel}.</li>
 *   <li>Battery rule per slot: solar feeds the load first, surplus charges the
 *       battery, a deficit is drawn from the battery down to the reserve, the
 *       rest is bought from the grid ({@link #energyStep}).</li>
 * </ul>
 * The only decision per slot is whether the aerator is on.
 *
 * <p>Contract type (Claude). Implementation: fishpond.sim.DiscretizedTankDayModel.
 */
public interface TankDayModel {

    /** Number of slots T (96 for 15-minute slots). */
    int slots();

    double slotHours();

    /** Number of oxygen levels D; level 0 is the lowest. */
    int oxygenLevels();

    /** Oxygen concentration that a level stands for, mg/L. */
    double oxygenMgL(int level);

    int initialOxygenLevel();

    double oxygenThresholdMgL();

    /** True when the level is below the farmer's oxygen threshold. */
    boolean belowThreshold(int level);

    /** Oxygen level at the end of {@code slot}, starting at {@code level}. */
    int nextOxygenLevel(int slot, int level, boolean aeratorOn);

    /** Largest energy this tank's battery share can hold, kWh. */
    double batteryCapacityKwh();

    /** Energy this tank's battery share must keep for a grid outage, kWh. */
    double batteryReserveKwh();

    double initialBatteryKwh();

    /** Battery and grid effect of one slot. */
    EnergyStep energyStep(int slot, double batteryKwh, boolean aeratorOn);

    /** Grid price during {@code slot}, VND/kWh. */
    double priceVndPerKwh(int slot);
}
