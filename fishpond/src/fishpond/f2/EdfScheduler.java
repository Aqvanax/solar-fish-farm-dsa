package fishpond.f2;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/**
 * CORE — earliest-deadline-first with a priority queue, scanning slots in order.
 *
 * <p>At slot t: jobs whose window opens at t join the queue; jobs whose
 * deadline has passed leave it; then the free capacity of t goes to the queued
 * jobs with the earliest deadlines (ties: the job listed first), each at most
 * once. Optimal when every slot runs at most one pump; with several pumps per
 * slot it can lose to max flow. O((J + T + R) log J) for R assigned runs,
 * plus O(J·T) to create the output table.
 */
public final class EdfScheduler implements PumpScheduler {

    @Override
    public PumpAssignment schedule(List<PumpJob> jobs, int[] freeCapacity) {
        PumpScheduler.requireValidCapacity(freeCapacity);
        int slots = freeCapacity.length;
        int[] remaining = new int[jobs.size()];
        List<List<Integer>> opening = new ArrayList<>();
        for (int t = 0; t < slots; t++) {
            opening.add(new ArrayList<>());
        }
        for (int j = 0; j < jobs.size(); j++) {
            remaining[j] = jobs.get(j).slotsNeeded();
            if (remaining[j] > 0 && jobs.get(j).earliest() < slots) {
                opening.get(jobs.get(j).earliest()).add(j);
            }
        }

        PriorityQueue<Integer> waiting = new PriorityQueue<>(
                Comparator.<Integer>comparingInt(j -> jobs.get(j).deadline()).thenComparingInt(j -> j));
        boolean[][] runs = new boolean[jobs.size()][slots];
        int used = 0;
        for (int t = 0; t < slots; t++) {
            waiting.addAll(opening.get(t));
            while (!waiting.isEmpty() && jobs.get(waiting.peek()).deadline() < t) {
                waiting.poll();
            }
            List<Integer> ranThisSlot = new ArrayList<>();
            while (ranThisSlot.size() < freeCapacity[t] && !waiting.isEmpty()) {
                int j = waiting.poll();
                runs[j][t] = true;
                remaining[j]--;
                used++;
                ranThisSlot.add(j);
            }
            for (int j : ranThisSlot) {
                if (remaining[j] > 0) {
                    waiting.add(j);
                }
            }
        }
        return new PumpAssignment(runs, used);
    }
}
