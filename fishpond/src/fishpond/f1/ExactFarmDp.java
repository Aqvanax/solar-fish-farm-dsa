package fishpond.f1;

import fishpond.sim.DiscreteScore;
import java.util.Arrays;

/**
 * Exact (c): the single-tank shortest path on the JOINT state of all tanks,
 * (slot, oxygen level of every tank, battery level), with 2^N on/off
 * combinations per slot. Solved by relaxing every state in slot order (a
 * topological order, as in fishpond.baseline.SingleTankDp), so its time does
 * not depend on how cheap the best plan is: the answer key must finish on
 * every window. Same forward filling, exact battery carried per
 * state, same score and tie-break. The answer key for (a) and (b) at small
 * size: S = B·D^N states per slot, O(T·S·2^N·N) time, O(T·S) memory for the
 * parent pointers. Refuses sizes above {@code maxStates}.
 */
public final class ExactFarmDp implements MultiTankScheduler {

    public static final long DEFAULT_MAX_STATES = 20_000_000L;
    private static final double BATTERY_EPS = 1e-9;

    private final int batteryLevels;
    private final long maxStates;

    public ExactFarmDp(int batteryLevels) {
        this(batteryLevels, DEFAULT_MAX_STATES);
    }

    public ExactFarmDp(int batteryLevels, long maxStates) {
        if (batteryLevels < 2) {
            throw new IllegalArgumentException("need at least 2 battery levels, got " + batteryLevels);
        }
        this.batteryLevels = batteryLevels;
        this.maxStates = maxStates;
    }

    /** States per slot for this model, B·D^N; Long.MAX_VALUE when that does not fit in a long. */
    public long statesPerSlot(FarmDayModel model) {
        long s = batteryLevels;
        try {
            for (int i = 0; i < model.tanks(); i++) {
                s = Math.multiplyExact(s, model.oxygenLevels());
            }
        } catch (ArithmeticException overflow) {
            return Long.MAX_VALUE;
        }
        return s;
    }

    @Override
    public FarmSchedule plan(FarmDayModel model) {
        long size = statesPerSlot(model);
        // A plain size * slots can wrap to a small or negative number and slip past the limit.
        if (size > maxStates / Math.max(1, model.slots())) {
            throw new IllegalArgumentException("exact DP needs " + size + " states x " + model.slots()
                    + " slots > limit " + maxStates + "; use fewer tanks, levels or slots");
        }
        int tanks = model.tanks();
        int slots = model.slots();
        int levels = model.oxygenLevels();
        int states = (int) size;
        int combos = 1 << tanks;
        double kwhPerLevel = model.batteryCapacityKwh() / (batteryLevels - 1);

        int[] start = new int[tanks];
        for (int i = 0; i < tanks; i++) {
            start[i] = model.initialOxygenLevel(i);
        }
        double[] cost = new double[states];
        double[] battery = new double[states];
        int[] below = new int[states];
        Arrays.fill(below, -1);
        int first = encode(start, batteryLevel(model.initialBatteryKwh(), kwhPerLevel), levels);
        below[first] = 0;
        battery[first] = model.initialBatteryKwh();

        int[][] parent = new int[slots][states];
        int[][] action = new int[slots][states];
        int[] oxygen = new int[tanks];
        int[] nextOxygen = new int[tanks];

        for (int t = 0; t < slots; t++) {
            double[] nCost = new double[states];
            double[] nBattery = new double[states];
            int[] nBelow = new int[states];
            Arrays.fill(nBelow, -1);
            for (int s = 0; s < states; s++) {
                if (below[s] < 0) {
                    continue;
                }
                decode(s, oxygen, levels);
                for (int mask = 0; mask < combos; mask++) {
                    int b = below[s];
                    for (int i = 0; i < tanks; i++) {
                        nextOxygen[i] = model.nextOxygenLevel(i, t, oxygen[i], (mask >> i & 1) == 1);
                        b += model.belowThreshold(nextOxygen[i]) ? 1 : 0;
                    }
                    EnergyStep e = model.energyStep(t, battery[s], Integer.bitCount(mask));
                    double c = cost[s] + e.costVnd();
                    int target = encode(nextOxygen, batteryLevel(e.nextBatteryKwh(), kwhPerLevel), levels);
                    if (nBelow[target] < 0 || compare(b, c, e.nextBatteryKwh(),
                            nBelow[target], nCost[target], nBattery[target]) < 0) {
                        nBelow[target] = b;
                        nCost[target] = c;
                        nBattery[target] = e.nextBatteryKwh();
                        parent[t][target] = s;
                        action[t][target] = mask;
                    }
                }
            }
            below = nBelow;
            cost = nCost;
            battery = nBattery;
        }

        int best = -1;
        for (int s = 0; s < states; s++) {
            if (below[s] >= 0 && (best < 0
                    || compare(below[s], cost[s], battery[s], below[best], cost[best], battery[best]) < 0)) {
                best = s;
            }
        }
        boolean[][] on = new boolean[tanks][slots];
        for (int t = slots - 1, s = best; t >= 0; t--) {
            for (int i = 0; i < tanks; i++) {
                on[i][t] = (action[t][s] >> i & 1) == 1;
            }
            s = parent[t][s];
        }
        return new FarmSchedule(on);
    }

    /** State = battery level + B·(oxygen[0] + D·oxygen[1] + ...). */
    private int encode(int[] oxygen, int batteryLevel, int levels) {
        int code = 0;
        for (int i = oxygen.length - 1; i >= 0; i--) {
            code = code * levels + oxygen[i];
        }
        return code * batteryLevels + batteryLevel;
    }

    private void decode(int state, int[] oxygen, int levels) {
        int code = state / batteryLevels;
        for (int i = 0; i < oxygen.length; i++) {
            oxygen[i] = code % levels;
            code /= levels;
        }
    }

    private int batteryLevel(double kwh, double kwhPerLevel) {
        int level = (int) Math.round(kwh / kwhPerLevel);
        return Math.max(0, Math.min(batteryLevels - 1, level));
    }

    private static int compare(int b1, double c1, double kwh1, int b2, double c2, double kwh2) {
        if (b1 != b2) {
            return Integer.compare(b1, b2);
        }
        if (Math.abs(c1 - c2) > DiscreteScore.COST_EPS) {
            return Double.compare(c1, c2);
        }
        if (Math.abs(kwh1 - kwh2) > BATTERY_EPS) {
            return Double.compare(kwh2, kwh1);
        }
        return 0;
    }
}
