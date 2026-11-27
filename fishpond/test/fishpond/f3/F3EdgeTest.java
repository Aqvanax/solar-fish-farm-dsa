package fishpond.f3;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fishpond.FakeModels;
import fishpond.baseline.RescanExtremes;
import fishpond.baseline.SortedWindowMedian;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Edge cases for F3: windows of 1-3, streams made of very few values,
 * -0.0 next to 0.0 (equal as numbers, different as Double keys), infinities;
 * exact threshold values for the hysteresis; a monitor fed at the day's edges.
 */
class F3EdgeTest {

    private static final double[] NASTY = {-1, -0.0, 0.0, 1, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};

    @Test
    void medianMatchesSortedWindowOnNastyValues() {
        Random rnd = new Random(31);
        for (int w = 1; w <= 6; w++) {
            for (int k = 0; k < 300; k++) {
                TwoHeapMedian mine = new TwoHeapMedian(w);
                SortedWindowMedian ref = new SortedWindowMedian(w);
                int pool = 2 + rnd.nextInt(NASTY.length - 1);
                for (int i = 0; i < 40; i++) {
                    double x = NASTY[rnd.nextInt(pool)];
                    mine.add(x);
                    ref.add(x);
                    assertEquals(ref.size(), mine.size(), "size, w=" + w);
                    assertEquals(ref.median(), mine.median(), 0.0, "w=" + w + " step " + i);
                }
            }
        }
    }

    @Test
    void medianOfAnEmptyWindowThrowsAndBadWindowIsRejected() {
        assertThrows(IllegalStateException.class, () -> new TwoHeapMedian(3).median());
        assertThrows(IllegalArgumentException.class, () -> new TwoHeapMedian(0));
    }

    @Test
    void medianStaysCorrectOverAVeryLongStream() {
        Random rnd = new Random(32);
        TwoHeapMedian mine = new TwoHeapMedian(15);
        SortedWindowMedian ref = new SortedWindowMedian(15);
        for (int i = 0; i < 200_000; i++) {
            double x = Math.round(rnd.nextGaussian() * 20) / 10.0; // 0.1 mg/L steps: many repeats
            mine.add(x);
            ref.add(x);
            assertEquals(ref.median(), mine.median(), 0.0, "step " + i);
        }
    }

    @Test
    void dequeMatchesRescanOnNastyValues() {
        Random rnd = new Random(33);
        for (int w = 1; w <= 6; w++) {
            for (int k = 0; k < 300; k++) {
                MonotonicDequeExtremes mine = new MonotonicDequeExtremes(w);
                RescanExtremes ref = new RescanExtremes(w);
                int pool = 2 + rnd.nextInt(NASTY.length - 1);
                for (int i = 0; i < 40; i++) {
                    double x = NASTY[rnd.nextInt(pool)];
                    mine.add(x);
                    ref.add(x);
                    assertEquals(ref.max(), mine.max(), 0.0, "max, w=" + w);
                    assertEquals(ref.min(), mine.min(), 0.0, "min, w=" + w);
                }
            }
        }
    }

    @Test
    void hysteresisFiresExactlyOnTheLinesBothWays() {
        Hysteresis low = new Hysteresis(Hysteresis.Direction.LOW, 5.0, 5.3);
        assertFalse(low.update(5.0000001));
        assertTrue(low.update(5.0), "raise on the line");
        assertTrue(low.update(5.2999999), "still on between the lines");
        assertFalse(low.update(5.3), "clear on the line");

        Hysteresis high = new Hysteresis(Hysteresis.Direction.HIGH, 2.0, 1.5);
        assertFalse(high.update(1.9999));
        assertTrue(high.update(2.0));
        assertTrue(high.update(1.5001));
        assertFalse(high.update(1.5));
        assertThrows(IllegalArgumentException.class, () -> new Hysteresis(Hysteresis.Direction.LOW, 5, 5));
        assertThrows(IllegalArgumentException.class, () -> new Hysteresis(Hysteresis.Direction.HIGH, 2, 2));
    }

    @Test
    void hysteresisIgnoresAMissingReading() {
        Hysteresis low = new Hysteresis(Hysteresis.Direction.LOW, 5.0, 5.3);
        assertFalse(low.update(Double.NaN));
        assertTrue(low.update(4.0));
        assertTrue(low.update(Double.NaN), "a missing value must not clear the alarm");
    }

    private static FakeModels.Tank calmTank() {
        int slots = 96;
        return new FakeModels.Tank(slots, 10, 5, 7, new int[slots], new int[slots], new double[slots],
                new double[slots], 0, 0, 0, 0.75);
    }

    @Test
    void monitorRaisesOnTheFirstMinuteIfTheTankStartsBelow() {
        TankMonitor m = new TankMonitor(0, calmTank(), TankMonitor.Settings.defaults());
        Optional<Alert> a = m.update(0, 3.0, 3.0, 0, false);
        assertTrue(a.isPresent());
        assertEquals(Alert.Kind.LOW_OXYGEN, a.get().kind());
        assertEquals(0, a.get().rescueMinutes(), "already below: no time left");
    }

    @Test
    void monitorSurvivesADayWithNoReadingsAndMinutesPastMidnight() {
        TankMonitor m = new TankMonitor(0, calmTank(), TankMonitor.Settings.defaults());
        for (int minute = 0; minute < 1440; minute++) {
            assertTrue(m.update(minute, Double.NaN, 7, 0, false).isEmpty());
        }
        assertDoesNotThrow(() -> m.update(1500, 3.0, 7.0, 0, true));
        Optional<Alert> late = m.update(1501, 3.0, 7.0, 0, true);
        assertFalse(m.tier1Alarm() && late.isPresent() && late.get().rescueMinutes() < 0);
    }

    @Test
    void oneSpikeDoesNotRaiseButASustainedDropDoes() {
        TankMonitor m = new TankMonitor(0, calmTank(), TankMonitor.Settings.defaults());
        for (int minute = 0; minute < 30; minute++) {
            assertTrue(m.update(minute, minute == 20 ? 0.5 : 7.0, 7.0, 0.75, true).isEmpty(), "spike at 20");
        }
        boolean raised = false;
        for (int minute = 30; minute < 60; minute++) {
            raised |= m.update(minute, 4.0, 4.0, 0.75, true).isPresent();
        }
        assertTrue(raised, "15-minute median below 5 must raise tier 1");
    }

    @Test
    void boardOnEmptyAndTies() {
        AlertBoard board = new AlertBoard();
        assertNull(board.next());
        assertTrue(board.sorted().isEmpty());
        Alert drift = new Alert(0, 10, 3, Alert.Kind.SENSOR_DRIFT, 5);
        Alert lowA = new Alert(2, 30, 1, Alert.Kind.LOW_OXYGEN, 60);
        Alert lowB = new Alert(1, 30, 1, Alert.Kind.LOW_OXYGEN, 60);
        board.raise(drift);
        board.raise(lowA);
        board.raise(lowB);
        assertEquals(List.of(lowB, lowA, drift), board.sorted(), "urgent first even with a longer rescue time");
        assertEquals(3, board.size(), "sorted() must not empty the board");
        assertEquals(lowB, board.next());
    }
}
