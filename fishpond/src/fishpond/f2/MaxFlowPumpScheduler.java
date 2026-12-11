package fishpond.f2;

import java.util.Arrays;
import java.util.List;
import java.util.function.IntFunction;

/**
 * CORE — builds the source → pump → slot → sink network and reads the
 * assignment back from the flow on pump → slot edges. Uses {@link EdmondsKarp}.
 *
 * <p>Capacities: source → pump j = slots j needs; pump j → slot t = 1 for every
 * t in j's window (at most once per slot); slot t → sink = free pumps in t.
 * One unit of flow = one pump-slot run for free, so the max flow is the most
 * free runs possible.
 */
public final class MaxFlowPumpScheduler implements PumpScheduler {

    private final IntFunction<? extends MaxFlow> newNetwork;

    public MaxFlowPumpScheduler() {
        this(EdmondsKarp::new);
    }

    /** Same network on another max-flow algorithm; {@code newNetwork} gets the vertex count. */
    public MaxFlowPumpScheduler(IntFunction<? extends MaxFlow> newNetwork) {
        this.newNetwork = newNetwork;
    }

    @Override
    public PumpAssignment schedule(List<PumpJob> jobs, int[] freeCapacity) {
        PumpScheduler.requireValidCapacity(freeCapacity);
        int jobCount = jobs.size();
        int slots = freeCapacity.length;
        int source = 0;
        int firstJob = 1;
        int firstSlot = firstJob + jobCount;
        int sink = firstSlot + slots;
        MaxFlow network = newNetwork.apply(sink + 1);

        int[][] runEdge = new int[jobCount][slots];
        for (int j = 0; j < jobCount; j++) {
            PumpJob job = jobs.get(j);
            network.addEdge(source, firstJob + j, job.slotsNeeded());
            Arrays.fill(runEdge[j], -1);
            for (int t = job.earliest(); t <= Math.min(job.deadline(), slots - 1); t++) {
                runEdge[j][t] = network.addEdge(firstJob + j, firstSlot + t, 1);
            }
        }
        for (int t = 0; t < slots; t++) {
            network.addEdge(firstSlot + t, sink, freeCapacity[t]);
        }

        long used = network.maxFlow(source, sink);
        boolean[][] runs = new boolean[jobCount][slots];
        for (int j = 0; j < jobCount; j++) {
            for (int t = 0; t < slots; t++) {
                runs[j][t] = runEdge[j][t] >= 0 && network.flowOn(runEdge[j][t]) == 1;
            }
        }
        return new PumpAssignment(runs, (int) used);
    }
}
