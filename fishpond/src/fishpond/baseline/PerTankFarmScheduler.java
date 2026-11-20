package fishpond.baseline;

import fishpond.f1.EnergyStep;
import fishpond.f1.FarmDayModel;
import fishpond.f1.FarmSchedule;
import fishpond.f1.MultiTankScheduler;
import fishpond.f1.SingleTankScheduler;
import fishpond.f1.TankDayModel;

/**
 * Baseline for several tanks: plans every tank on its own with a single-tank
 * scheduler that only looks at oxygen (always-on, threshold), ignoring that the
 * battery is shared.
 */
public final class PerTankFarmScheduler implements MultiTankScheduler {

    private final SingleTankScheduler single;

    public PerTankFarmScheduler(SingleTankScheduler single) {
        this.single = single;
    }

    @Override
    public FarmSchedule plan(FarmDayModel model) {
        boolean[][] on = new boolean[model.tanks()][];
        for (int i = 0; i < model.tanks(); i++) {
            on[i] = single.plan(new OxygenOnlyView(model, i)).aeratorOn();
        }
        return new FarmSchedule(on);
    }

    /** One tank's oxygen as a TankDayModel; energy is not meaningful here. */
    private record OxygenOnlyView(FarmDayModel farm, int tank) implements TankDayModel {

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
            return 0;
        }

        @Override
        public double batteryReserveKwh() {
            return 0;
        }

        @Override
        public double initialBatteryKwh() {
            return 0;
        }

        @Override
        public EnergyStep energyStep(int slot, double batteryKwh, boolean aeratorOn) {
            throw new UnsupportedOperationException("oxygen-only view has no energy model");
        }

        @Override
        public double priceVndPerKwh(int slot) {
            return farm.priceVndPerKwh(slot);
        }
    }
}
