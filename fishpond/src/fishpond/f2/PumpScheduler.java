package fishpond.f2;

import java.util.List;

/**
 * Places pumps into slots where leftover solar power can run them for free.
 *
 * <p>{@code freeCapacity[t]} = how many pumps slot t can run for free.
 * Goal: maximise {@link PumpAssignment#freeSlotsUsed()}, respecting each job's
 * window and running a job at most once per slot.
 *
 * <p>Contract type (Claude). Implementations: {@link EdfScheduler} and
 * {@link MaxFlowPumpScheduler} (student), a fixed-hours baseline (Claude).
 */
public interface PumpScheduler {

    PumpAssignment schedule(List<PumpJob> jobs, int[] freeCapacity);

    /** Shared input check, so every scheduler rejects the same bad input the same way. */
    static void requireValidCapacity(int[] freeCapacity) {
        for (int t = 0; t < freeCapacity.length; t++) {
            if (freeCapacity[t] < 0) {
                throw new IllegalArgumentException("free capacity of slot " + t + " is " + freeCapacity[t]
                        + "; it must be >= 0");
            }
        }
    }
}
