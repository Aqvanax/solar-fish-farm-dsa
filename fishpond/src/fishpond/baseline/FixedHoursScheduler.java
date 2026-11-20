package fishpond.baseline;

import fishpond.f2.PumpAssignment;
import fishpond.f2.PumpJob;
import fishpond.f2.PumpScheduler;
import java.util.List;

/**
 * Baseline: every pump runs at fixed hours, the first {@code slotsNeeded}
 * slots of its window, whatever the sun does. Only slots that happen to have
 * free capacity count as free (jobs take capacity in list order).
 */
public final class FixedHoursScheduler implements PumpScheduler {

    @Override
    public PumpAssignment schedule(List<PumpJob> jobs, int[] freeCapacity) {
        int[] left = freeCapacity.clone();
        boolean[][] runs = new boolean[jobs.size()][freeCapacity.length];
        int total = 0;
        for (int j = 0; j < jobs.size(); j++) {
            PumpJob job = jobs.get(j);
            for (int t = job.earliest(); t < job.earliest() + job.slotsNeeded(); t++) {
                if (left[t] > 0) {
                    left[t]--;
                    runs[j][t] = true;
                    total++;
                }
            }
        }
        return new PumpAssignment(runs, total);
    }
}
