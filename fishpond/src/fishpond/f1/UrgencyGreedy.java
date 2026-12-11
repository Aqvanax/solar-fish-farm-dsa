package fishpond.f1;

import java.util.Comparator;
import java.util.PriorityQueue;

/**
 * CORE — greedy (b): slot by slot, serve tanks in order of urgency with a
 * priority queue ({@link Urgency}).
 *
 * <p>How many aerators run in slot t:
 * <ol>
 *   <li>every tank with urgency 0 runs (off would end the slot below the
 *       threshold), whatever it costs;</li>
 *   <li>then, most urgent first, one more tank runs while that extra aerator is
 *       free: it adds no grid cost and leaves the battery where it would have
 *       been, i.e. it only uses solar that a full battery would waste. Tanks
 *       already at the top oxygen level are skipped.</li>
 * </ol>
 * No look-ahead: it never pre-aerates before an expensive slot. That is the gap
 * the shortest-path planner closes. O(T·N·(T + log N)) with the O(T) urgency walk.
 */
public final class UrgencyGreedy implements MultiTankScheduler {

    private static final double FREE_EPS = 1e-9;

    @Override
    public FarmSchedule plan(FarmDayModel model) {
        int tanks = model.tanks();
        int slots = model.slots();
        boolean[][] on = new boolean[tanks][slots];
        int[] level = new int[tanks];
        for (int i = 0; i < tanks; i++) {
            level[i] = model.initialOxygenLevel(i);
        }
        double battery = model.initialBatteryKwh();

        for (int t = 0; t < slots; t++) {
            int[] urgency = new int[tanks];
            PriorityQueue<Integer> queue = new PriorityQueue<>(
                    Comparator.<Integer>comparingInt(i -> urgency[i]).thenComparingInt(i -> i));
            for (int i = 0; i < tanks; i++) {
                urgency[i] = Urgency.slotsLeft(model, i, t, level[i]);
                queue.add(i);
            }
            int running = 0;
            while (!queue.isEmpty() && urgency[queue.peek()] == 0) {
                on[queue.poll()][t] = true;
                running++;
            }
            while (!queue.isEmpty()) {
                int i = queue.poll();
                if (level[i] < model.oxygenLevels() - 1 && extraIsFree(model, t, battery, running)) {
                    on[i][t] = true;
                    running++;
                }
            }
            for (int i = 0; i < tanks; i++) {
                level[i] = model.nextOxygenLevel(i, t, level[i], on[i][t]);
            }
            battery = model.energyStep(t, battery, running).nextBatteryKwh();
        }
        return new FarmSchedule(on);
    }

    private static boolean extraIsFree(FarmDayModel model, int slot, double battery, int running) {
        EnergyStep now = model.energyStep(slot, battery, running);
        EnergyStep more = model.energyStep(slot, battery, running + 1);
        return more.costVnd() <= now.costVnd() + FREE_EPS
                && more.nextBatteryKwh() >= now.nextBatteryKwh() - FREE_EPS;
    }
}
