package fishpond.sim;

/** Runs the continuous oxygen equation across one slot in 1-minute steps. */
public final class SlotIntegrator {

    private SlotIntegrator() {
    }

    public static double oxygenAfterSlot(TankPhysics physics, TankDay day, int slot, double oxygen,
            boolean aeratorOn) {
        return integrate(physics, day, slot, oxygen, aeratorOn, null);
    }

    /**
     * Same as {@link #oxygenAfterSlot} but also writes the oxygen value after
     * each substep into {@code trace} (length SUBSTEPS_PER_SLOT) when given.
     */
    static double integrate(TankPhysics physics, TankDay day, int slot, double oxygen,
            boolean aeratorOn, double[] trace) {
        int n = TankPhysics.SUBSTEPS_PER_SLOT;
        double dt = day.slotHours() / n;
        double water = day.waterTempC()[slot];
        double sinceMeal = day.hoursSinceMeal()[slot];
        double o = oxygen;
        for (int i = 0; i < n; i++) {
            double rate = physics.oxygenRate(o, water, day.biomassKg(), day.weightG(),
                    sinceMeal + i * dt, aeratorOn);
            o = Math.max(0.0, o + rate * dt);
            if (trace != null) {
                trace[i] = o;
            }
        }
        return o;
    }
}
