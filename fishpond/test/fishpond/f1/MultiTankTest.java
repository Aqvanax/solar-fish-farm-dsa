package fishpond.f1;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fishpond.baseline.AlwaysOnScheduler;
import fishpond.baseline.PerTankFarmScheduler;
import fishpond.sim.DiscreteScore;
import fishpond.sim.DiscreteScorer;
import fishpond.sim.DiscretizedFarmDayModel;
import fishpond.sim.Farm;
import fishpond.sim.TruncatedFarmDayModel;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Multi-tank F1: exact joint DP (c) as the answer key for sequential (a) and greedy (b). */
class MultiTankTest {

    private static final LocalDate SUNNY_MONDAY = LocalDate.of(2024, 4, 8);
    private static final LocalDate RAINY_DAY = LocalDate.of(2024, 12, 10);
    private static final int SMALL_LEVELS = 13;
    private static final int SMALL_BATTERY = 10;
    private static Farm farm;

    @BeforeAll
    static void load() throws IOException {
        farm = Farm.loadDefault();
    }

    private static DiscretizedFarmDayModel small(LocalDate date, double battery) {
        double[] o = new double[farm.params().tankCount()];
        Arrays.fill(o, 6.5);
        return new DiscretizedFarmDayModel(farm, date, SMALL_LEVELS, 0.0, 9.0, o, battery);
    }

    private static int[] startLevels(FarmDayModel m) {
        int[] l = new int[m.tanks()];
        for (int i = 0; i < m.tanks(); i++) {
            l[i] = m.initialOxygenLevel(i);
        }
        return l;
    }

    private static DiscreteScore score(FarmDayModel m, MultiTankScheduler s) {
        FarmSchedule plan = s.plan(m);
        assertEquals(m.tanks(), plan.tanks());
        assertEquals(m.slots(), plan.slots());
        return DiscreteScorer.score(m, plan);
    }

    /** Tries all 2^(N·T) farm schedules; only for N·T <= 20. */
    private static DiscreteScore bruteForce(FarmDayModel m) {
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

    @Test
    void exactMatchesBruteForceOnATinyNightWindow() {
        DiscretizedFarmDayModel day = small(SUNNY_MONDAY, 0.0);
        for (int start : new int[] {0, 80}) {
            FarmDayModel m = new TruncatedFarmDayModel(day, start, 4, startLevels(day),
                    day.batteryReserveKwh());
            DiscreteScore exact = score(m, new ExactFarmDp(SMALL_BATTERY));
            DiscreteScore best = bruteForce(m);
            assertEquals(best.slotsBelow(), exact.slotsBelow(), "window " + start);
            assertEquals(best.costVnd(), exact.costVnd(), 1e-6, "window " + start);
        }
    }

    @Test
    void sequentialAndGreedyNeverBeatTheExactAnswer() {
        DiscretizedFarmDayModel day = small(SUNNY_MONDAY, 0.0);
        for (int start : new int[] {0, 64}) {
            FarmDayModel m = new TruncatedFarmDayModel(day, start, 24, startLevels(day), 3.0);
            DiscreteScore exact = score(m, new ExactFarmDp(SMALL_BATTERY));
            for (MultiTankScheduler other : new MultiTankScheduler[] {
                    new SequentialScheduler(), new UrgencyGreedy()}) {
                DiscreteScore s = score(m, other);
                assertTrue(exact.slotsBelow() <= s.slotsBelow(), other + " window " + start);
                if (exact.slotsBelow() == s.slotsBelow()) {
                    // The exact DP rounds the battery to 10 levels; allow 2 %.
                    assertTrue(exact.costVnd() <= s.costVnd() * 1.02 + 1.0,
                            other + " window " + start + ": exact " + exact + " vs " + s);
                }
            }
        }
    }

    @Test
    void fullDaysStaySafeAndCostNoMoreThanAlwaysOn() {
        for (LocalDate date : new LocalDate[] {SUNNY_MONDAY, RAINY_DAY}) {
            DiscretizedFarmDayModel m = DiscretizedFarmDayModel.standard(farm, date, 6.5, 6.0);
            DiscreteScore always = score(m, new PerTankFarmScheduler(new AlwaysOnScheduler()));
            for (MultiTankScheduler s : new MultiTankScheduler[] {
                    new SequentialScheduler(), new UrgencyGreedy()}) {
                DiscreteScore mine = score(m, s);
                assertTrue(mine.slotsBelow() <= always.slotsBelow(), date + " " + s);
                assertTrue(mine.costVnd() <= always.costVnd() + 1.0, date + " " + s + ": " + mine);
            }
        }
    }

    @Test
    void sequentialIsNoWorseThanGreedyOnFullDays() {
        for (LocalDate date : new LocalDate[] {SUNNY_MONDAY, RAINY_DAY}) {
            DiscretizedFarmDayModel m = DiscretizedFarmDayModel.standard(farm, date, 6.5, 6.0);
            DiscreteScore seq = score(m, new SequentialScheduler());
            DiscreteScore greedy = score(m, new UrgencyGreedy());
            assertTrue(seq.compareTo(greedy) <= 0 || seq.costVnd() <= greedy.costVnd() * 1.01,
                    date + ": sequential " + seq + " vs greedy " + greedy);
        }
    }

    @Test
    void urgencyCountsSlotsBeforeDroppingBelow() {
        DiscretizedFarmDayModel m = DiscretizedFarmDayModel.standard(farm, SUNNY_MONDAY, 6.5, 6.0);
        int bottom = 0;
        assertEquals(0, Urgency.slotsLeft(m, 0, 0, bottom), "already at the bottom level");
        int u = Urgency.slotsLeft(m, 0, 0, m.initialOxygenLevel(0));
        int level = m.initialOxygenLevel(0);
        for (int t = 0; t < u; t++) {
            level = m.nextOxygenLevel(0, t, level, false);
            assertTrue(!m.belowThreshold(level), "slot " + t + " should still be safe");
        }
    }

    @Test
    void exactRefusesSizesItCannotHold() {
        DiscretizedFarmDayModel m = DiscretizedFarmDayModel.standard(farm, SUNNY_MONDAY, 6.5, 6.0);
        assertThrows(IllegalArgumentException.class, () -> new ExactFarmDp(201).plan(m));
    }
}
