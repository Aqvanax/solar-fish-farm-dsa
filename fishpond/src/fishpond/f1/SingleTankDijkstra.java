package fishpond.f1;

import fishpond.sim.DiscreteScore;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * CORE — Dijkstra on the state graph (slot, oxygen level, battery level): the
 * cheapest path from the dawn state to any state at the end of the day, where
 * an edge is one slot with the aerator off or on.
 *
 * <p>Edge weight = (1 if the slot ends below the threshold, grid cost of the
 * slot), compared in that order. Both parts are never negative, which is what
 * Dijkstra needs: a vertex taken from the heap is final. The search stops at
 * the first end-of-day vertex taken from the heap, so vertices dearer than the
 * best plan are never expanded.
 *
 * <p>The battery is a real number: each vertex keeps the exact battery of its
 * best path, and the battery level only decides which states count as the
 * same. Ties on (below, cost) go to the record with more battery, so among
 * equally cheap plans the search follows the one that keeps the battery
 * higher along the way. Because one path is kept per battery level, the plan
 * is the cheapest on this rounded grid, not for a battery of any real value.
 *
 * <p>Only the vertices reached are stored, in a hash map (a few thousand of the
 * (T+1)·D·B possible). The heap is lazy: an improved vertex is pushed again
 * and the stale copy is skipped when it comes out.
 */
public final class SingleTankDijkstra implements SingleTankScheduler {

    /** Battery levels between 0 and capacity. */
    public static final int DEFAULT_BATTERY_LEVELS = 201;

    private static final double BATTERY_EPS = 1e-9;

    private final int batteryLevels;
    private int settled;
    private int pushes;

    public SingleTankDijkstra() {
        this(DEFAULT_BATTERY_LEVELS);
    }

    public SingleTankDijkstra(int batteryLevels) {
        if (batteryLevels < 2) {
            throw new IllegalArgumentException("need at least 2 battery levels, got " + batteryLevels);
        }
        this.batteryLevels = batteryLevels;
    }

    /** Vertices taken from the heap (made final) in the last {@link #plan} call. */
    public int settled() {
        return settled;
    }

    /** Heap insertions in the last {@link #plan} call, stale copies included. */
    public int pushes() {
        return pushes;
    }

    /** Best known path to one vertex. */
    private static final class Label {
        int below;
        double cost;
        double battery;
        int parent = -1;
        boolean on;
        boolean done;

        Label(int below, double cost, double battery) {
            this.below = below;
            this.cost = cost;
            this.battery = battery;
        }
    }

    /** A heap record: the label of {@code vertex} when it was pushed. */
    private record Entry(int below, double cost, double battery, int vertex) {
    }

    @Override
    public TankSchedule plan(TankDayModel model) {
        int slots = model.slots();
        int states = model.oxygenLevels() * batteryLevels;
        double kwhPerLevel = model.batteryCapacityKwh() / (batteryLevels - 1);
        // Vertex = slot * states + oxygen * batteryLevels + battery; slot t = the state at the START of slot t.
        Map<Integer, Label> labels = new HashMap<>();
        PriorityQueue<Entry> heap = new PriorityQueue<>(SingleTankDijkstra::compare);
        settled = 0;
        pushes = 0;

        int start = model.initialOxygenLevel() * batteryLevels + batteryLevel(model.initialBatteryKwh(), kwhPerLevel);
        labels.put(start, new Label(0, 0.0, model.initialBatteryKwh()));
        heap.add(new Entry(0, 0.0, model.initialBatteryKwh(), start));
        pushes++;

        while (!heap.isEmpty()) {
            int u = heap.poll().vertex();
            Label lu = labels.get(u);
            if (lu.done) {
                continue; // stale copy: u was already taken out with a better label
            }
            lu.done = true;
            settled++;
            int t = u / states;
            if (t == slots) {
                return rebuild(u, labels, slots); // nothing left in the heap is cheaper
            }
            int oxygen = (u % states) / batteryLevels;
            for (boolean on : new boolean[] {false, true}) {
                int nextOxygen = model.nextOxygenLevel(t, oxygen, on);
                EnergyStep e = model.energyStep(t, lu.battery, on);
                if (e.costVnd() < 0) {
                    throw new IllegalArgumentException("Dijkstra needs non-negative costs; slot " + t + " costs "
                            + e.costVnd() + " VND");
                }
                int v = (t + 1) * states + nextOxygen * batteryLevels + batteryLevel(e.nextBatteryKwh(), kwhPerLevel);
                Entry cand = new Entry(lu.below + (model.belowThreshold(nextOxygen) ? 1 : 0),
                        lu.cost + e.costVnd(), e.nextBatteryKwh(), v);
                Label lv = labels.get(v);
                if (lv == null) {
                    lv = new Label(cand.below(), cand.cost(), cand.battery());
                    labels.put(v, lv);
                } else if (lv.done || compare(cand, entry(lv, v)) >= 0) {
                    continue;
                } else {
                    lv.below = cand.below();
                    lv.cost = cand.cost();
                    lv.battery = cand.battery();
                }
                lv.parent = u;
                lv.on = on;
                heap.add(cand);
                pushes++;
            }
        }
        throw new IllegalStateException("no path to the end of the day");
    }

    private static Entry entry(Label l, int vertex) {
        return new Entry(l.below, l.cost, l.battery, vertex);
    }

    private int batteryLevel(double kwh, double kwhPerLevel) {
        int level = (int) Math.round(kwh / kwhPerLevel);
        return Math.max(0, Math.min(batteryLevels - 1, level));
    }

    /** Walks the parent links back from the end vertex to slot 0. */
    private static TankSchedule rebuild(int end, Map<Integer, Label> labels, int slots) {
        boolean[] on = new boolean[slots];
        int v = end;
        for (int t = slots - 1; t >= 0; t--) {
            Label l = labels.get(v);
            on[t] = l.on;
            v = l.parent;
        }
        return new TankSchedule(on);
    }

    /** Fewer slots below first, then lower cost, then more battery left. */
    private static int compare(Entry a, Entry b) {
        if (a.below() != b.below()) {
            return Integer.compare(a.below(), b.below());
        }
        if (Math.abs(a.cost() - b.cost()) > DiscreteScore.COST_EPS) {
            return Double.compare(a.cost(), b.cost());
        }
        if (Math.abs(a.battery() - b.battery()) > BATTERY_EPS) {
            return Double.compare(b.battery(), a.battery());
        }
        return 0;
    }
}
