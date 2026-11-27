package fishpond;

import fishpond.f1.EnergyStep;
import fishpond.f1.FarmDayModel;
import fishpond.f1.TankDayModel;
import java.util.Random;

/**
 * Tiny hand-made day models for edge-case tests: oxygen level moves by a
 * whole number of levels per slot, the battery follows the contract rule
 * (solar first, surplus charges, deficit drawn down to the reserve, rest from
 * the grid). Small enough for brute force, and any shape can be forced.
 */
public final class FakeModels {

    private FakeModels() {
    }

    /** Battery rule shared by both models. */
    static EnergyStep step(double battery, double solar, double load, double capacity, double reserve,
            double price) {
        double net = solar - load;
        if (net >= 0) {
            return new EnergyStep(Math.min(capacity, battery + net), 0, 0);
        }
        double draw = Math.min(-net, Math.max(0, battery - reserve));
        double grid = -net - draw;
        return new EnergyStep(battery - draw, grid, grid * price);
    }

    /** One tank: level += up[t] with the aerator on, -= down[t] with it off, clamped to 0..levels-1. */
    public record Tank(int slots, int levels, int threshold, int start, int[] up, int[] down, double[] solar,
            double[] price, double capacity, double reserve, double startBattery, double aeratorKwh)
            implements TankDayModel {

        public static Tank random(Random rnd, int slots, int levels, boolean battery) {
            int[] up = new int[slots];
            int[] down = new int[slots];
            double[] solar = new double[slots];
            double[] price = new double[slots];
            for (int t = 0; t < slots; t++) {
                up[t] = rnd.nextInt(3);
                down[t] = rnd.nextInt(3);
                solar[t] = rnd.nextBoolean() ? 0 : rnd.nextDouble() * 1.5;
                price[t] = 1000 + rnd.nextInt(3000);
            }
            double cap = battery ? 0.5 + rnd.nextDouble() * 2.5 : 0;
            return new Tank(slots, levels, 1 + rnd.nextInt(levels - 1), rnd.nextInt(levels), up, down, solar,
                    price, cap, cap * rnd.nextDouble() * 0.3, cap * rnd.nextDouble(), 0.75);
        }

        @Override
        public double slotHours() {
            return 0.25;
        }

        @Override
        public int oxygenLevels() {
            return levels;
        }

        @Override
        public double oxygenMgL(int level) {
            return level;
        }

        @Override
        public int initialOxygenLevel() {
            return start;
        }

        @Override
        public double oxygenThresholdMgL() {
            return threshold;
        }

        @Override
        public boolean belowThreshold(int level) {
            return level < threshold;
        }

        @Override
        public int nextOxygenLevel(int slot, int level, boolean aeratorOn) {
            int next = level + (aeratorOn ? up[slot] : -down[slot]);
            return Math.max(0, Math.min(levels - 1, next));
        }

        @Override
        public double batteryCapacityKwh() {
            return capacity;
        }

        @Override
        public double batteryReserveKwh() {
            return reserve;
        }

        @Override
        public double initialBatteryKwh() {
            return startBattery;
        }

        @Override
        public EnergyStep energyStep(int slot, double batteryKwh, boolean aeratorOn) {
            return step(batteryKwh, solar[slot], aeratorOn ? aeratorKwh : 0, capacity, reserve, price[slot]);
        }

        @Override
        public double priceVndPerKwh(int slot) {
            return price[slot];
        }
    }

    /** Several tanks sharing one battery; tank i moves by up[i][t] / down[i][t]. */
    public record Farm(int tanks, int slots, int levels, int threshold, int[] start, int[][] up, int[][] down,
            double[] solar, double[] price, double capacity, double reserve, double startBattery,
            double aeratorKwh) implements FarmDayModel {

        public static Farm random(Random rnd, int tanks, int slots, int levels, boolean battery) {
            int[] start = new int[tanks];
            int[][] up = new int[tanks][slots];
            int[][] down = new int[tanks][slots];
            for (int i = 0; i < tanks; i++) {
                start[i] = rnd.nextInt(levels);
                for (int t = 0; t < slots; t++) {
                    up[i][t] = rnd.nextInt(3);
                    down[i][t] = rnd.nextInt(3);
                }
            }
            double[] solar = new double[slots];
            double[] price = new double[slots];
            for (int t = 0; t < slots; t++) {
                solar[t] = rnd.nextBoolean() ? 0 : rnd.nextDouble() * 1.5 * tanks;
                price[t] = 1000 + rnd.nextInt(3000);
            }
            double cap = battery ? 0.5 + rnd.nextDouble() * 2.5 * tanks : 0;
            return new Farm(tanks, slots, levels, 1 + rnd.nextInt(levels - 1), start, up, down, solar, price,
                    cap, cap * rnd.nextDouble() * 0.3, cap * rnd.nextDouble(), 0.75);
        }

        /** A farm of any size whose dynamics never matter (for size checks). */
        public static Farm flat(int tanks, int slots, int levels) {
            return new Farm(tanks, slots, levels, 1, new int[tanks], new int[tanks][slots], new int[tanks][slots],
                    new double[slots], new double[slots], 1, 0, 0, 0.75);
        }

        @Override
        public double slotHours() {
            return 0.25;
        }

        @Override
        public int oxygenLevels() {
            return levels;
        }

        @Override
        public double oxygenMgL(int level) {
            return level;
        }

        @Override
        public int initialOxygenLevel(int tank) {
            return start[tank];
        }

        @Override
        public boolean belowThreshold(int level) {
            return level < threshold;
        }

        @Override
        public int nextOxygenLevel(int tank, int slot, int level, boolean aeratorOn) {
            int next = level + (aeratorOn ? up[tank][slot] : -down[tank][slot]);
            return Math.max(0, Math.min(levels - 1, next));
        }

        @Override
        public double batteryCapacityKwh() {
            return capacity;
        }

        @Override
        public double batteryReserveKwh() {
            return reserve;
        }

        @Override
        public double initialBatteryKwh() {
            return startBattery;
        }

        @Override
        public EnergyStep energyStep(int slot, double batteryKwh, int aeratorsOn) {
            return step(batteryKwh, solar[slot], aeratorsOn * aeratorKwh, capacity, reserve, price[slot]);
        }

        @Override
        public double solarKwh(int slot) {
            return solar[slot];
        }

        @Override
        public double aeratorKwhPerSlot() {
            return aeratorKwh;
        }

        @Override
        public double priceVndPerKwh(int slot) {
            return price[slot];
        }
    }
}
