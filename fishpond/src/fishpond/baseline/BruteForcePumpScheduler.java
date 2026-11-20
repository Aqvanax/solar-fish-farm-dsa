package fishpond.baseline;

import fishpond.f2.PumpAssignment;
import fishpond.f2.PumpJob;
import fishpond.f2.PumpScheduler;
import java.util.ArrayList;
import java.util.List;

/**
 * Answer key for tiny F2 instances: tries every subset of (job, slot) cells
 * inside the windows. Exponential; refuses more than {@link #MAX_CELLS} cells.
 */
public final class BruteForcePumpScheduler implements PumpScheduler {

    public static final int MAX_CELLS = 22;

    private List<PumpJob> jobs;
    private int[] cellJob;
    private int[] cellSlot;
    private int[] left;
    private int[] needLeft;
    private boolean[] pick;
    private boolean[] bestPick;
    private int best;

    @Override
    public PumpAssignment schedule(List<PumpJob> jobs, int[] freeCapacity) {
        List<int[]> cells = new ArrayList<>();
        for (int j = 0; j < jobs.size(); j++) {
            for (int t = jobs.get(j).earliest(); t <= jobs.get(j).deadline(); t++) {
                cells.add(new int[] {j, t});
            }
        }
        if (cells.size() > MAX_CELLS) {
            throw new IllegalArgumentException("brute force allows <= " + MAX_CELLS + " cells");
        }
        this.jobs = jobs;
        this.cellJob = cells.stream().mapToInt(c -> c[0]).toArray();
        this.cellSlot = cells.stream().mapToInt(c -> c[1]).toArray();
        this.left = freeCapacity.clone();
        this.needLeft = jobs.stream().mapToInt(PumpJob::slotsNeeded).toArray();
        this.pick = new boolean[cells.size()];
        this.bestPick = new boolean[cells.size()];
        this.best = -1;
        search(0, 0);

        boolean[][] runs = new boolean[jobs.size()][freeCapacity.length];
        for (int c = 0; c < bestPick.length; c++) {
            if (bestPick[c]) {
                runs[cellJob[c]][cellSlot[c]] = true;
            }
        }
        return new PumpAssignment(runs, best);
    }

    private void search(int cell, int count) {
        if (cell == pick.length) {
            if (count > best) {
                best = count;
                System.arraycopy(pick, 0, bestPick, 0, pick.length);
            }
            return;
        }
        int j = cellJob[cell];
        int t = cellSlot[cell];
        if (left[t] > 0 && needLeft[j] > 0) {
            left[t]--;
            needLeft[j]--;
            pick[cell] = true;
            search(cell + 1, count + 1);
            pick[cell] = false;
            left[t]++;
            needLeft[j]++;
        }
        search(cell + 1, count);
    }
}
