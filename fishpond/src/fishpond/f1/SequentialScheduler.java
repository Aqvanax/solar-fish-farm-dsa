package fishpond.f1;

import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.IntStream;

/**
 * Sequential (a): tanks in order of urgency at slot 0 (most urgent first,
 * ties by index); each tank runs {@link SingleTankDijkstra} on the farm with the
 * tanks before it already fixed and the tanks after it off. The earlier
 * tanks take the cheap energy first, so the order matters (brief: try all
 * 4! orders at small size). N single-tank plans + O(N log N) for the order.
 */
public final class SequentialScheduler implements MultiTankScheduler {

    private final SingleTankScheduler single;
    private final int[] fixedOrder;

    public SequentialScheduler() {
        this(new SingleTankDijkstra(), null);
    }

    /** {@code order} = tank indices to plan in this order, or null for urgency order. */
    public SequentialScheduler(SingleTankScheduler single, int[] order) {
        this.single = single;
        this.fixedOrder = order == null ? null : order.clone();
    }

    @Override
    public FarmSchedule plan(FarmDayModel model) {
        int tanks = model.tanks();
        int[] order = fixedOrder != null ? fixedOrder.clone() : urgencyOrder(model);
        requirePermutation(order, tanks);
        boolean[][] on = new boolean[tanks][];
        int[] runningSoFar = new int[model.slots()];
        for (int tank : order) {
            on[tank] = single.plan(new FarmTankView(model, tank, runningSoFar)).aeratorOn();
            for (int t = 0; t < model.slots(); t++) {
                runningSoFar[t] += on[tank][t] ? 1 : 0;
            }
        }
        return new FarmSchedule(on);
    }

    /** Every tank exactly once; otherwise a tank would be planned twice and another never. */
    private static void requirePermutation(int[] order, int tanks) {
        if (order.length != tanks) {
            throw new IllegalArgumentException("order lists " + order.length + " tanks, farm has " + tanks);
        }
        boolean[] seen = new boolean[tanks];
        for (int tank : order) {
            if (tank < 0 || tank >= tanks || seen[tank]) {
                throw new IllegalArgumentException("order " + Arrays.toString(order)
                        + " must list each tank 0.." + (tanks - 1) + " exactly once");
            }
            seen[tank] = true;
        }
    }

    static int[] urgencyOrder(FarmDayModel model) {
        int[] urgency = new int[model.tanks()];
        for (int i = 0; i < model.tanks(); i++) {
            urgency[i] = Urgency.slotsLeft(model, i, 0, model.initialOxygenLevel(i));
        }
        return IntStream.range(0, model.tanks()).boxed()
                .sorted(Comparator.<Integer>comparingInt(i -> urgency[i]).thenComparingInt(i -> i))
                .mapToInt(Integer::intValue)
                .toArray();
    }

    @Override
    public String toString() {
        return fixedOrder == null ? "sequential(urgency)" : "sequential" + Arrays.toString(fixedOrder);
    }
}
