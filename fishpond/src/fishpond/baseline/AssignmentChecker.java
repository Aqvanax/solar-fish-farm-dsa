package fishpond.baseline;

import fishpond.f2.PumpAssignment;
import fishpond.f2.PumpJob;
import java.util.List;

/** Validates a {@link PumpAssignment} against its instance. */
public final class AssignmentChecker {

    private AssignmentChecker() {
    }

    /** Returns null when valid, otherwise a message naming the first violation. */
    public static String violation(List<PumpJob> jobs, int[] freeCapacity, PumpAssignment a) {
        boolean[][] runs = a.runs();
        if (runs == null || runs.length != jobs.size()) {
            return "runs must have one row per job";
        }
        int[] used = new int[freeCapacity.length];
        int total = 0;
        for (int j = 0; j < jobs.size(); j++) {
            PumpJob job = jobs.get(j);
            if (runs[j].length != freeCapacity.length) {
                return "row " + j + " must have one cell per slot";
            }
            int count = 0;
            for (int t = 0; t < freeCapacity.length; t++) {
                if (!runs[j][t]) {
                    continue;
                }
                if (t < job.earliest() || t > job.deadline()) {
                    return job.name() + " runs in slot " + t + " outside its window";
                }
                count++;
                used[t]++;
            }
            if (count > job.slotsNeeded()) {
                return job.name() + " runs " + count + " slots but needs only " + job.slotsNeeded();
            }
            total += count;
        }
        for (int t = 0; t < freeCapacity.length; t++) {
            if (used[t] > freeCapacity[t]) {
                return "slot " + t + " runs " + used[t] + " pumps, capacity " + freeCapacity[t];
            }
        }
        if (total != a.freeSlotsUsed()) {
            return "freeSlotsUsed says " + a.freeSlotsUsed() + " but runs has " + total;
        }
        return null;
    }
}
