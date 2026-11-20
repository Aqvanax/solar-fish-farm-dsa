package fishpond.f2;

import java.util.List;

/**
 * CORE — written by the student (plan: 4/12).
 *
 * <p>Builds the source → pump → slot → sink network and reads the assignment
 * back from the flow on pump → slot edges. Uses {@link EdmondsKarp}.
 */
public final class MaxFlowPumpScheduler implements PumpScheduler {

    @Override
    public PumpAssignment schedule(List<PumpJob> jobs, int[] freeCapacity) {
        throw new UnsupportedOperationException("TODO(student): MaxFlowPumpScheduler.schedule");
    }
}
