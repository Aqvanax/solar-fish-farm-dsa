package fishpond.f2;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fishpond.baseline.AssignmentChecker;
import fishpond.baseline.BruteForcePumpScheduler;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Edge cases for F2: max flow against the minimum cut (max-flow min-cut theorem)
 * on random graphs with parallel, opposite, self and zero edges; huge
 * capacities; pump instances with empty input, windows past the horizon and
 * slots with no free power.
 */
class F2EdgeTest {

    private record Edge(int from, int to, int cap) {
    }

    /** Smallest s-t cut by trying every vertex subset that holds s and not t. */
    private static long minCut(int n, List<Edge> edges, int s, int t) {
        long best = Long.MAX_VALUE;
        for (int mask = 0; mask < (1 << n); mask++) {
            if ((mask >> s & 1) == 0 || (mask >> t & 1) == 1) {
                continue;
            }
            long cut = 0;
            for (Edge e : edges) {
                if ((mask >> e.from() & 1) == 1 && (mask >> e.to() & 1) == 0) {
                    cut += e.cap();
                }
            }
            best = Math.min(best, cut);
        }
        return best;
    }

    @Test
    void maxFlowEqualsMinCutAndFlowsAreValidOnRandomGraphs() {
        Random rnd = new Random(21);
        for (int k = 0; k < 2000; k++) {
            int n = 2 + rnd.nextInt(6);
            List<Edge> edges = new ArrayList<>();
            int m = rnd.nextInt(16);
            for (int i = 0; i < m; i++) {
                edges.add(new Edge(rnd.nextInt(n), rnd.nextInt(n), rnd.nextInt(6)));
            }
            int s = rnd.nextInt(n);
            int t = (s + 1 + rnd.nextInt(n - 1)) % n;
            EdmondsKarp ek = new EdmondsKarp(n);
            int[] ids = edges.stream().mapToInt(e -> ek.addEdge(e.from(), e.to(), e.cap())).toArray();
            long flow = ek.maxFlow(s, t);
            assertEquals(minCut(n, edges, s, t), flow, "case " + k + " " + edges);

            long[] net = new long[n];
            for (int i = 0; i < edges.size(); i++) {
                int f = ek.flowOn(ids[i]);
                assertTrue(f >= 0 && f <= edges.get(i).cap(), "capacity, case " + k);
                net[edges.get(i).from()] -= f;
                net[edges.get(i).to()] += f;
            }
            for (int v = 0; v < n; v++) {
                long expected = v == s ? -flow : v == t ? flow : 0;
                assertEquals(expected, net[v], "conservation at " + v + ", case " + k);
            }
        }
    }

    @Test
    void maxFlowHandlesCapacitiesNearIntMax() {
        EdmondsKarp ek = new EdmondsKarp(3);
        ek.addEdge(0, 1, Integer.MAX_VALUE);
        ek.addEdge(0, 1, Integer.MAX_VALUE);
        ek.addEdge(1, 2, Integer.MAX_VALUE);
        ek.addEdge(1, 2, Integer.MAX_VALUE);
        assertEquals(2L * Integer.MAX_VALUE, ek.maxFlow(0, 2));
    }

    @Test
    void maxFlowIsZeroWhenTheSinkCannotBeReached() {
        EdmondsKarp ek = new EdmondsKarp(4);
        ek.addEdge(0, 1, 5);
        ek.addEdge(2, 3, 5);
        ek.addEdge(3, 0, 5);
        assertEquals(0, ek.maxFlow(0, 3));
    }

    @Test
    void askingForTheMaxFlowTwiceGivesTheSameAnswer() {
        EdmondsKarp ek = new EdmondsKarp(3);
        ek.addEdge(0, 1, 4);
        ek.addEdge(1, 2, 3);
        assertEquals(3, ek.maxFlow(0, 2));
        assertEquals(3, ek.maxFlow(0, 2), "the max flow of the network did not change");
        ek.addEdge(1, 2, 5);
        assertEquals(4, ek.maxFlow(0, 2), "an edge added later is used on the next call");
        assertThrows(IllegalStateException.class, () -> ek.maxFlow(1, 2), "flow for another pair");
    }

    @Test
    void maxFlowRejectsBadInput() {
        assertThrows(IllegalArgumentException.class, () -> new EdmondsKarp(1));
        EdmondsKarp ek = new EdmondsKarp(2);
        assertThrows(IllegalArgumentException.class, () -> ek.addEdge(0, 2, 1));
        assertThrows(IllegalArgumentException.class, () -> ek.addEdge(0, 1, -1));
        assertThrows(IllegalArgumentException.class, () -> ek.maxFlow(1, 1));
        assertThrows(IllegalArgumentException.class, () -> ek.flowOn(0));
    }

    /** Same job with its window cut to the horizon, so brute force can index every slot. */
    private static List<PumpJob> clipped(List<PumpJob> jobs, int slots) {
        List<PumpJob> out = new ArrayList<>();
        for (PumpJob j : jobs) {
            if (j.earliest() >= slots) {
                continue;
            }
            int deadline = Math.min(j.deadline(), slots - 1);
            out.add(new PumpJob(j.name(), j.earliest(), deadline,
                    Math.min(j.slotsNeeded(), deadline - j.earliest() + 1)));
        }
        return out;
    }

    @Test
    void schedulersStayValidAndMaxFlowStaysOptimalAtTheEdges() {
        Random rnd = new Random(22);
        for (int k = 0; k < 1500; k++) {
            int slots = rnd.nextInt(6);
            int[] free = new int[slots];
            for (int t = 0; t < slots; t++) {
                free[t] = rnd.nextInt(3);
            }
            List<PumpJob> jobs = new ArrayList<>();
            int count = rnd.nextInt(4);
            for (int j = 0; j < count; j++) {
                int earliest = rnd.nextInt(slots + 2);
                int deadline = earliest + rnd.nextInt(4);
                jobs.add(new PumpJob("p" + j, earliest, deadline, rnd.nextInt(deadline - earliest + 2)));
            }
            PumpAssignment flow = new MaxFlowPumpScheduler().schedule(jobs, free);
            PumpAssignment edf = new EdfScheduler().schedule(jobs, free);
            assertNull(AssignmentChecker.violation(jobs, free, flow), "max flow, case " + k);
            assertNull(AssignmentChecker.violation(jobs, free, edf), "EDF, case " + k);
            int best = new BruteForcePumpScheduler().schedule(clipped(jobs, slots), free).freeSlotsUsed();
            assertEquals(best, flow.freeSlotsUsed(), "max flow, case " + k + " " + jobs);
            assertTrue(edf.freeSlotsUsed() <= best, "EDF, case " + k);
        }
    }

    @Test
    void bothSchedulersTreatNegativeFreeCapacityTheSameWay() {
        List<PumpJob> jobs = List.of(new PumpJob("p", 0, 1, 1));
        int[] free = {-1, 1};
        assertThrows(IllegalArgumentException.class, () -> new MaxFlowPumpScheduler().schedule(jobs, free));
        assertThrows(IllegalArgumentException.class, () -> new EdfScheduler().schedule(jobs, free));
    }
}
