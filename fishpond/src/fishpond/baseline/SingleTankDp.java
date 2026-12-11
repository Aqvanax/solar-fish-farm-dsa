package fishpond.baseline;

import fishpond.f1.EnergyStep;
import fishpond.f1.SingleTankScheduler;
import fishpond.f1.TankDayModel;
import fishpond.f1.TankSchedule;
import fishpond.sim.DiscreteScore;
import java.util.Arrays;

/**
 * Baseline (the core until 04/12): the same shortest path as
 * {@code SingleTankDijkstra}, found by relaxing every edge in slot order, which
 * is a topological order of the state DAG (one Bellman–Ford pass). Works for
 * any sign of the weights and takes the same time every day, but must solve
 * every reachable state; kept to compare against Dijkstra (F1.9).
 *
 * <p>Filled forward ("cheapest way to reach this state"), because the battery
 * is a real number: each state carries the exact battery of its best path, and
 * the battery level is only used to decide which states count as the same.
 *
 * <p>Score, compared in order: fewer slots ending below the threshold, then
 * lower cost. Tie-break: higher battery left, then the state reached first
 * (aerator off is tried before on). An infeasible day needs no special case:
 * it just ends with slotsBelow &gt; 0.
 */
public final class SingleTankDp implements SingleTankScheduler {

    /** Battery levels between 0 and capacity. */
    public static final int DEFAULT_BATTERY_LEVELS = 201;

    private static final double BATTERY_EPS = 1e-9;

    private final int batteryLevels;
    private int reached;

    public SingleTankDp() {
        this(DEFAULT_BATTERY_LEVELS);
    }

    public SingleTankDp(int batteryLevels) {
        if (batteryLevels < 2) {
            throw new IllegalArgumentException("need at least 2 battery levels, got " + batteryLevels);
        }
        this.batteryLevels = batteryLevels;
    }

    /** States reached (and so relaxed) in the last {@link #plan} call, dawn state included. */
    public int reached() {
        return reached;
    }

    @Override
    public TankSchedule plan(TankDayModel model) {
        int slots = model.slots();
        int states = model.oxygenLevels() * batteryLevels;
        double kwhPerLevel = model.batteryCapacityKwh() / (batteryLevels - 1);

        // State index = oxygen * batteryLevels + battery. parent[t][x] / action[t][x]:
        // state x at the END of slot t came from state parent[t][x] by choosing action[t][x].
        Layer current = new Layer(states);
        current.set(index(model.initialOxygenLevel(), batteryLevel(model.initialBatteryKwh(), kwhPerLevel)),
                0, 0.0, model.initialBatteryKwh());
        int[][] parent = new int[slots][states];
        boolean[][] action = new boolean[slots][states];
        reached = 1;

        for (int t = 0; t < slots; t++) {
            Layer next = new Layer(states);
            for (int s = 0; s < states; s++) {
                if (!current.reached(s)) {
                    continue;
                }
                if (t > 0) {
                    reached++;
                }
                int oxygen = s / batteryLevels;
                for (boolean on : new boolean[] {false, true}) {
                    int nextOxygen = model.nextOxygenLevel(t, oxygen, on);
                    EnergyStep e = model.energyStep(t, current.battery[s], on);
                    int below = current.below[s] + (model.belowThreshold(nextOxygen) ? 1 : 0);
                    double cost = current.cost[s] + e.costVnd();
                    int target = index(nextOxygen, batteryLevel(e.nextBatteryKwh(), kwhPerLevel));
                    if (next.improvedBy(target, below, cost, e.nextBatteryKwh())) {
                        next.set(target, below, cost, e.nextBatteryKwh());
                        parent[t][target] = s;
                        action[t][target] = on;
                    }
                }
            }
            current = next;
        }
        return rebuild(current, parent, action, slots);
    }

    private int index(int oxygen, int battery) {
        return oxygen * batteryLevels + battery;
    }

    private int batteryLevel(double kwh, double kwhPerLevel) {
        int level = (int) Math.round(kwh / kwhPerLevel);
        return Math.max(0, Math.min(batteryLevels - 1, level));
    }

    /** Picks the best end state, then walks the parent pointers back to slot 0. */
    private static TankSchedule rebuild(Layer last, int[][] parent, boolean[][] action, int slots) {
        int best = -1;
        for (int s = 0; s < last.below.length; s++) {
            if (last.reached(s) && (best < 0 || last.better(s, best))) {
                best = s;
            }
        }
        boolean[] on = new boolean[slots];
        int s = best;
        for (int t = slots - 1; t >= 0; t--) {
            on[t] = action[t][s];
            s = parent[t][s];
        }
        return new TankSchedule(on);
    }

    /** One column of the book: best score and exact battery for every state. */
    private static final class Layer {
        final int[] below;
        final double[] cost;
        final double[] battery;

        Layer(int states) {
            below = new int[states];
            cost = new double[states];
            battery = new double[states];
            Arrays.fill(below, -1);
        }

        boolean reached(int s) {
            return below[s] >= 0;
        }

        void set(int s, int b, double c, double kwh) {
            below[s] = b;
            cost[s] = c;
            battery[s] = kwh;
        }

        boolean improvedBy(int s, int b, double c, double kwh) {
            return !reached(s) || compare(b, c, kwh, below[s], cost[s], battery[s]) < 0;
        }

        boolean better(int s, int other) {
            return compare(below[s], cost[s], battery[s], below[other], cost[other], battery[other]) < 0;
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
}
