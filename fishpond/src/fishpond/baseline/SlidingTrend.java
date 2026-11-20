package fishpond.baseline;

import java.util.ArrayDeque;

/**
 * F3 tier 2 (Claude): least-squares line through the last w readings, updated
 * in O(1) per reading with running sums of t, t^2, x and t*x. Used as the
 * baseline early-warning tier: "at this slope, the threshold is reached in
 * about X minutes".
 *
 * <p>Time is the reading index (one per minute). Sums are kept relative to the
 * oldest index in the window... no: they use absolute indices; with a day of
 * 1440 readings the sums stay far inside double precision.
 */
public final class SlidingTrend {

    private final int window;
    private final ArrayDeque<double[]> points = new ArrayDeque<>();
    private double sumT;
    private double sumTT;
    private double sumX;
    private double sumTX;
    private long nextT;

    public SlidingTrend(int window) {
        if (window < 2) {
            throw new IllegalArgumentException("trend needs a window of at least 2");
        }
        this.window = window;
    }

    public void add(double value) {
        double t = nextT++;
        points.addLast(new double[] {t, value});
        sumT += t;
        sumTT += t * t;
        sumX += value;
        sumTX += t * value;
        if (points.size() > window) {
            double[] old = points.removeFirst();
            sumT -= old[0];
            sumTT -= old[0] * old[0];
            sumX -= old[1];
            sumTX -= old[0] * old[1];
        }
    }

    public int size() {
        return points.size();
    }

    /** Slope in mg/L per reading; NaN until two readings exist. */
    public double slope() {
        int n = points.size();
        double den = n * sumTT - sumT * sumT;
        if (n < 2 || den == 0) {
            return Double.NaN;
        }
        return (n * sumTX - sumT * sumX) / den;
    }

    /** Fitted value at the newest reading. */
    public double fittedNow() {
        int n = points.size();
        double b = slope();
        double a = (sumX - b * sumT) / n;
        return a + b * (nextT - 1);
    }

    /** Readings until the line falls to {@code threshold}; infinite if not falling. */
    public double readingsUntil(double threshold) {
        double b = slope();
        if (Double.isNaN(b) || b >= 0) {
            return Double.POSITIVE_INFINITY;
        }
        return Math.max(0, (threshold - fittedNow()) / b);
    }
}
