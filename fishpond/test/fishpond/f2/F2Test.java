package fishpond.f2;

import static fishpond.TestSupport.implemented;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fishpond.baseline.AssignmentChecker;
import fishpond.baseline.BruteForcePumpScheduler;
import fishpond.baseline.FixedHoursScheduler;
import fishpond.baseline.SyntheticPumpJobs;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Baselines always run; the student's classes are SKIPPED until written. */
class F2Test {

    private static final List<PumpJob> SMALL_JOBS = List.of(
            new PumpJob("a", 0, 2, 2), new PumpJob("b", 1, 3, 2), new PumpJob("c", 0, 1, 1));
    private static final int[] SMALL_CAP = {1, 1, 1, 1};

    @Test
    void bruteForceAndFixedHoursAreValid() {
        PumpAssignment best = new BruteForcePumpScheduler().schedule(SMALL_JOBS, SMALL_CAP);
        assertNull(AssignmentChecker.violation(SMALL_JOBS, SMALL_CAP, best));
        assertEquals(4, best.freeSlotsUsed());
        PumpAssignment fixed = new FixedHoursScheduler().schedule(SMALL_JOBS, SMALL_CAP);
        assertNull(AssignmentChecker.violation(SMALL_JOBS, SMALL_CAP, fixed));
        assertTrue(fixed.freeSlotsUsed() <= best.freeSlotsUsed());
    }

    @Test
    void edmondsKarpOnTheClassicNetwork() {
        // Six-vertex textbook network, max flow 23.
        long flow = implemented(() -> {
            EdmondsKarp ek = new EdmondsKarp(6);
            int[][] e = {{0, 1, 16}, {0, 2, 13}, {1, 3, 12}, {2, 1, 4}, {2, 4, 14},
                    {3, 2, 9}, {3, 5, 20}, {4, 3, 7}, {4, 5, 4}};
            for (int[] x : e) {
                ek.addEdge(x[0], x[1], x[2]);
            }
            return ek.maxFlow(0, 5);
        });
        assertEquals(23, flow);
    }

    @Test
    void edmondsKarpFlowRespectsCapacityAndConservation() {
        implemented(() -> {
            EdmondsKarp ek = new EdmondsKarp(4);
            int a = ek.addEdge(0, 1, 3);
            int b = ek.addEdge(0, 2, 2);
            int c = ek.addEdge(1, 2, 1);
            int d = ek.addEdge(1, 3, 2);
            int f = ek.addEdge(2, 3, 3);
            assertEquals(5, ek.maxFlow(0, 3));
            assertTrue(ek.flowOn(c) >= 0 && ek.flowOn(c) <= 1);
            assertEquals(ek.flowOn(a), ek.flowOn(c) + ek.flowOn(d));
            assertEquals(ek.flowOn(b) + ek.flowOn(c), ek.flowOn(f));
        });
    }

    @Test
    void maxFlowSchedulerIsOptimalOnRandomTinyInstances() {
        for (long seed = 1; seed <= 40; seed++) {
            SyntheticPumpJobs.Instance in = SyntheticPumpJobs.generate(3, 6, 3, 2, seed);
            if (cells(in.jobs()) > BruteForcePumpScheduler.MAX_CELLS) {
                continue;
            }
            PumpAssignment mine = implemented(
                    () -> new MaxFlowPumpScheduler().schedule(in.jobs(), in.freeCapacity()));
            assertNull(AssignmentChecker.violation(in.jobs(), in.freeCapacity(), mine), "seed " + seed);
            int best = new BruteForcePumpScheduler().schedule(in.jobs(), in.freeCapacity()).freeSlotsUsed();
            assertEquals(best, mine.freeSlotsUsed(), "seed " + seed);
        }
    }

    @Test
    void edfIsValidNeverBeatsTheOptimumAndIsOptimalWithOnePumpPerSlot() {
        for (long seed = 1; seed <= 40; seed++) {
            for (int maxCap : new int[] {1, 2}) {
                SyntheticPumpJobs.Instance in = SyntheticPumpJobs.generate(3, 6, 3, maxCap, seed);
                if (cells(in.jobs()) > BruteForcePumpScheduler.MAX_CELLS) {
                    continue;
                }
                PumpAssignment edf = implemented(
                        () -> new EdfScheduler().schedule(in.jobs(), in.freeCapacity()));
                assertNull(AssignmentChecker.violation(in.jobs(), in.freeCapacity(), edf), "seed " + seed);
                int best = new BruteForcePumpScheduler().schedule(in.jobs(), in.freeCapacity())
                        .freeSlotsUsed();
                assertTrue(edf.freeSlotsUsed() <= best);
                if (maxCap == 1) {
                    assertEquals(best, edf.freeSlotsUsed(), "EDF must be optimal at capacity 1, seed " + seed);
                }
            }
        }
    }

    private static int cells(List<PumpJob> jobs) {
        return jobs.stream().mapToInt(j -> j.deadline() - j.earliest() + 1).sum();
    }
}
