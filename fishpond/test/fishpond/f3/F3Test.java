package fishpond.f3;

import static fishpond.TestSupport.implemented;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fishpond.baseline.RescanExtremes;
import fishpond.baseline.SlidingTrend;
import fishpond.baseline.SortedWindowMedian;
import fishpond.f1.TankSchedule;
import fishpond.sim.Farm;
import fishpond.sim.SensorStream;
import fishpond.sim.TankDay;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Baselines and sensor stream always run; student classes SKIPPED until written. */
class F3Test {

    /** Streams that break naive implementations: duplicates, monotone runs, random. */
    private static double[][] streams() {
        Random rnd = new Random(11);
        double[] random = new double[3000];
        double[] dupes = new double[3000];
        double[] falling = new double[3000];
        for (int i = 0; i < 3000; i++) {
            random[i] = rnd.nextGaussian() * 2 + 6;
            dupes[i] = rnd.nextInt(4);
            falling[i] = 9 - i * 0.002;
        }
        return new double[][] {random, dupes, falling};
    }

    @Test
    void dequeMatchesRescanBaseline() {
        for (int w : new int[] {1, 2, 7, 60}) {
            for (double[] s : streams()) {
                SlidingExtremes mine = implemented(() -> new MonotonicDequeExtremes(w));
                RescanExtremes ref = new RescanExtremes(w);
                for (double x : s) {
                    implemented(() -> mine.add(x));
                    ref.add(x);
                    assertEquals(ref.max(), mine.max(), "max, w=" + w);
                    assertEquals(ref.min(), mine.min(), "min, w=" + w);
                    assertEquals(ref.size(), mine.size());
                }
            }
        }
    }

    @Test
    void dequeEmptyThrows() {
        SlidingExtremes mine = implemented(() -> new MonotonicDequeExtremes(5));
        assertEquals(0, (int) implemented(mine::size));
        assertThrows(IllegalStateException.class, mine::max);
    }

    @Test
    void twoHeapMedianMatchesSortedBaseline() {
        for (int w : new int[] {1, 2, 5, 60}) {
            for (double[] s : streams()) {
                SlidingMedian mine = implemented(() -> new TwoHeapMedian(w));
                SortedWindowMedian ref = new SortedWindowMedian(w);
                for (double x : s) {
                    implemented(() -> mine.add(x));
                    ref.add(x);
                    assertEquals(ref.median(), mine.median(), 1e-12, "w=" + w);
                    assertEquals(ref.size(), mine.size());
                }
            }
        }
    }

    @Test
    void hysteresisLowAlarm() {
        Hysteresis h = implemented(() -> new Hysteresis(Hysteresis.Direction.LOW, 5.0, 5.5));
        double[] readings = {6.0, 5.2, 4.9, 5.1, 5.4, 5.6, 5.3, 4.8};
        boolean[] expected = {false, false, true, true, true, false, false, true};
        for (int i = 0; i < readings.length; i++) {
            double x = readings[i];
            assertEquals(expected[i], implemented(() -> h.update(x)), "reading " + i);
        }
    }

    @Test
    void hysteresisRejectsBackwardThresholds() {
        implemented(() -> new Hysteresis(Hysteresis.Direction.LOW, 5.0, 5.5).isAlarm());
        assertThrows(IllegalArgumentException.class,
                () -> new Hysteresis(Hysteresis.Direction.LOW, 5.5, 5.0));
    }

    @Test
    void slidingTrendMatchesDirectLeastSquares() {
        SlidingTrend trend = new SlidingTrend(10);
        Random rnd = new Random(3);
        double[] x = new double[50];
        for (int i = 0; i < x.length; i++) {
            x[i] = 8 - 0.05 * i + rnd.nextGaussian() * 0.1;
            trend.add(x[i]);
        }
        double mt = 0;
        double mx = 0;
        for (int i = 40; i < 50; i++) {
            mt += i / 10.0;
            mx += x[i] / 10.0;
        }
        double num = 0;
        double den = 0;
        for (int i = 40; i < 50; i++) {
            num += (i - mt) * (x[i] - mx);
            den += (i - mt) * (i - mt);
        }
        assertEquals(num / den, trend.slope(), 1e-9);
        assertTrue(trend.readingsUntil(5.0) < Double.POSITIVE_INFINITY);
    }

    @Test
    void sensorStreamShowsInjectedAeratorFailure() throws IOException {
        Farm farm = Farm.loadDefault();
        TankDay day = farm.tankDay(LocalDate.of(2024, 4, 8), 1);
        SensorStream.Trace ok = SensorStream.generate(farm, day, TankSchedule.alwaysOn(96), 6.5,
                SensorStream.Faults.none(), 0.03, 1);
        SensorStream.Trace bad = SensorStream.generate(farm, day, TankSchedule.alwaysOn(96), 6.5,
                new SensorStream.Faults(0, -1, 0, 0, 0), 0.03, 1);
        assertFalse(ok.faultActive()[600]);
        assertTrue(bad.faultActive()[600]);
        assertEquals(0.0, bad.aeratorPowerKw()[600]);
        assertTrue(bad.truth()[180] < ok.truth()[180] - 1.0, "failed aerator must lose oxygen");
        assertTrue(bad.truth()[180] < bad.expected()[180] - 1.0, "residual must open up");
    }
}
