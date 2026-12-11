package fishpond.f1;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fishpond.FakeModels;
import fishpond.baseline.BruteForceSingleTank;
import fishpond.sim.DiscreteScore;
import fishpond.sim.DiscreteScorer;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Edge cases for F1 on hand-made models: no battery (where bucketing the
 * battery cannot matter, so the DPs must equal brute force exactly), one-slot
 * days, tanks that start below the line, days nothing can save, bad inputs.
 */
class F1EdgeTest {

    private static final double EPS = 1e-6;

    private static DiscreteScore bruteFarm(FarmDayModel m) {
        int n = m.tanks();
        int cells = n * m.slots();
        DiscreteScore best = null;
        for (long mask = 0; mask < (1L << cells); mask++) {
            boolean[][] on = new boolean[n][m.slots()];
            for (int c = 0; c < cells; c++) {
                on[c % n][c / n] = (mask >> c & 1) == 1;
            }
            DiscreteScore s = DiscreteScorer.score(m, new FarmSchedule(on));
            if (best == null || s.compareTo(best) < 0) {
                best = s;
            }
        }
        return best;
    }

    private static void assertSameScore(DiscreteScore expected, DiscreteScore actual, String what) {
        assertEquals(expected.slotsBelow(), actual.slotsBelow(), what + ": slots below");
        assertEquals(expected.costVnd(), actual.costVnd(), EPS, what + ": cost");
    }

    @Test
    void singleDpEqualsBruteForceWhenThereIsNoBattery() {
        Random rnd = new Random(1);
        for (int k = 0; k < 400; k++) {
            FakeModels.Tank m = FakeModels.Tank.random(rnd, 1 + rnd.nextInt(10), 2 + rnd.nextInt(5), false);
            DiscreteScore dp = DiscreteScorer.score(m, new SingleTankDijkstra().plan(m));
            assertSameScore(DiscreteScorer.score(m, new BruteForceSingleTank().plan(m)), dp, "case " + k);
        }
    }

    @Test
    void singleDpNeverHasMoreSlotsBelowThanBruteForceWithABattery() {
        Random rnd = new Random(2);
        for (int k = 0; k < 400; k++) {
            FakeModels.Tank m = FakeModels.Tank.random(rnd, 1 + rnd.nextInt(10), 2 + rnd.nextInt(5), true);
            DiscreteScore dp = DiscreteScorer.score(m, new SingleTankDijkstra().plan(m));
            DiscreteScore brute = DiscreteScorer.score(m, new BruteForceSingleTank().plan(m));
            assertTrue(dp.compareTo(brute) >= 0, "Dijkstra cannot beat brute force, case " + k);
            assertEquals(brute.slotsBelow(), dp.slotsBelow(), "case " + k);
        }
    }

    @Test
    void singleDpHandlesOneSlotStartBelowAndHopelessDays() {
        // One slot, already below, aerator cannot lift it: every plan ends 1 slot below.
        FakeModels.Tank hopeless = new FakeModels.Tank(1, 4, 3, 0, new int[] {0}, new int[] {2},
                new double[] {0}, new double[] {2000}, 0, 0, 0, 0.75);
        DiscreteScore s = DiscreteScorer.score(hopeless, new SingleTankDijkstra().plan(hopeless));
        assertEquals(1, s.slotsBelow());
        assertEquals(0, s.costVnd(), EPS, "a hopeless slot should not buy power for nothing");

        // Starts below, one slot of aeration lifts it: the plan must run it.
        FakeModels.Tank rescue = new FakeModels.Tank(1, 4, 2, 1, new int[] {2}, new int[] {1},
                new double[] {0}, new double[] {2000}, 0, 0, 0, 0.75);
        assertTrue(new SingleTankDijkstra().plan(rescue).on(0));
    }

    @Test
    void singleDpWithTheSmallestBatteryGridStillReturnsAFullPlan() {
        Random rnd = new Random(3);
        for (int k = 0; k < 100; k++) {
            FakeModels.Tank m = FakeModels.Tank.random(rnd, 1 + rnd.nextInt(8), 2 + rnd.nextInt(4), true);
            assertEquals(m.slots(), new SingleTankDijkstra(2).plan(m).slots());
        }
    }

    @Test
    void exactFarmDpEqualsBruteForceWhenThereIsNoBattery() {
        Random rnd = new Random(4);
        for (int k = 0; k < 200; k++) {
            int tanks = 1 + rnd.nextInt(3);
            int slots = 1 + rnd.nextInt(12 / tanks);
            FakeModels.Farm m = FakeModels.Farm.random(rnd, tanks, slots, 2 + rnd.nextInt(4), false);
            DiscreteScore dp = DiscreteScorer.score(m, new ExactFarmDp(2).plan(m));
            assertSameScore(bruteFarm(m), dp, "case " + k);
        }
    }

    @Test
    void exactFarmDpNeverHasMoreSlotsBelowThanBruteForceWithABattery() {
        Random rnd = new Random(5);
        for (int k = 0; k < 200; k++) {
            int tanks = 1 + rnd.nextInt(3);
            int slots = 1 + rnd.nextInt(12 / tanks);
            FakeModels.Farm m = FakeModels.Farm.random(rnd, tanks, slots, 2 + rnd.nextInt(4), true);
            DiscreteScore dp = DiscreteScorer.score(m, new ExactFarmDp(201).plan(m));
            DiscreteScore brute = bruteFarm(m);
            assertTrue(dp.compareTo(brute) >= 0, "case " + k);
            assertEquals(brute.slotsBelow(), dp.slotsBelow(), "case " + k);
        }
    }

    @Test
    void heuristicsNeverBeatTheOptimumAndAlwaysReturnFullPlans() {
        Random rnd = new Random(6);
        for (int k = 0; k < 200; k++) {
            int tanks = 1 + rnd.nextInt(3);
            int slots = 1 + rnd.nextInt(12 / tanks);
            FakeModels.Farm m = FakeModels.Farm.random(rnd, tanks, slots, 2 + rnd.nextInt(4), false);
            DiscreteScore best = bruteFarm(m);
            for (MultiTankScheduler s : new MultiTankScheduler[] {new UrgencyGreedy(), new SequentialScheduler()}) {
                FarmSchedule plan = s.plan(m);
                assertEquals(tanks, plan.tanks());
                assertEquals(slots, plan.slots());
                assertTrue(DiscreteScorer.score(m, plan).compareTo(best) >= 0, s + ", case " + k);
            }
        }
    }

    @Test
    void greedyAlwaysRunsATankThatWouldOtherwiseEndTheSlotBelow() {
        Random rnd = new Random(7);
        for (int k = 0; k < 300; k++) {
            FakeModels.Farm m = FakeModels.Farm.random(rnd, 1 + rnd.nextInt(4), 1 + rnd.nextInt(20),
                    2 + rnd.nextInt(6), true);
            boolean[][] on = new UrgencyGreedy().plan(m).on();
            int[] level = new int[m.tanks()];
            for (int i = 0; i < m.tanks(); i++) {
                level[i] = m.initialOxygenLevel(i);
            }
            for (int t = 0; t < m.slots(); t++) {
                for (int i = 0; i < m.tanks(); i++) {
                    if (m.belowThreshold(m.nextOxygenLevel(i, t, level[i], false))) {
                        assertTrue(on[i][t], "tank " + i + " slot " + t + ", case " + k);
                    }
                    level[i] = m.nextOxygenLevel(i, t, level[i], on[i][t]);
                }
            }
        }
    }

    @Test
    void sequentialRejectsAnOrderThatRepeatsATank() {
        FakeModels.Farm m = FakeModels.Farm.flat(2, 3, 3);
        SequentialScheduler s = new SequentialScheduler(new SingleTankDijkstra(), new int[] {0, 0});
        assertThrows(IllegalArgumentException.class, () -> s.plan(m));
    }

    @Test
    void sequentialRejectsAnOrderWithATankOutOfRange() {
        FakeModels.Farm m = FakeModels.Farm.flat(2, 3, 3);
        SequentialScheduler s = new SequentialScheduler(new SingleTankDijkstra(), new int[] {0, 2});
        assertThrows(IllegalArgumentException.class, () -> s.plan(m));
    }

    @Test
    void exactRefusesHugeFarmsInsteadOfOverflowing() {
        // 37^13 * 2 overflows a long; 1 << 31 overflows an int.
        for (int tanks : new int[] {13, 31, 40}) {
            FakeModels.Farm m = FakeModels.Farm.flat(tanks, 96, 37);
            assertThrows(IllegalArgumentException.class, () -> new ExactFarmDp(2).plan(m), tanks + " tanks");
        }
        // 2 battery levels * 2^62 = 2^63 wraps to a negative long; 2^65 wraps to 0. Both pass a plain "> limit".
        for (int tanks : new int[] {62, 64}) {
            FakeModels.Farm m = FakeModels.Farm.flat(tanks, 1, 2);
            assertThrows(IllegalArgumentException.class, () -> new ExactFarmDp(2).plan(m), tanks + " tanks");
        }
    }

    @Test
    void urgencyCountsTheWholeRestOfTheDayWhenNeverBelow() {
        FakeModels.Tank calm = new FakeModels.Tank(5, 4, 1, 3, new int[5], new int[5], new double[5],
                new double[5], 0, 0, 0, 0.75);
        assertEquals(5, Urgency.slotsLeft(calm, 0, 3));
        assertEquals(2, Urgency.slotsLeft(calm, 3, 3));
        FakeModels.Tank falling = new FakeModels.Tank(5, 4, 2, 3, new int[5], new int[] {1, 1, 1, 1, 1},
                new double[5], new double[5], 0, 0, 0, 0.75);
        assertEquals(1, Urgency.slotsLeft(falling, 0, 3), "3 -> 2 (ok) -> 1 (below at slot 1)");
        assertEquals(0, Urgency.slotsLeft(falling, 0, 2));
    }
}
