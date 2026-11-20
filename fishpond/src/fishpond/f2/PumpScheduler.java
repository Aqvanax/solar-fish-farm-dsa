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
}
