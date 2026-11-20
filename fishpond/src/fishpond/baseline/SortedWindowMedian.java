package fishpond.baseline;

import fishpond.f3.SlidingMedian;
import java.util.ArrayDeque;
import java.util.Arrays;

/** Baseline: copies and sorts the window on every query, O(w log w). */
public final class SortedWindowMedian implements SlidingMedian {

    private final int window;
    private final ArrayDeque<Double> values = new ArrayDeque<>();

    public SortedWindowMedian(int window) {
        if (window < 1) {
            throw new IllegalArgumentException("window must be >= 1");
        }
        this.window = window;
    }

    @Override
    public void add(double value) {
        values.addLast(value);
        if (values.size() > window) {
            values.removeFirst();
        }
    }

    @Override
    public double median() {
        if (values.isEmpty()) {
            throw new IllegalStateException("empty window");
        }
        double[] a = values.stream().mapToDouble(Double::doubleValue).toArray();
        Arrays.sort(a);
        int n = a.length;
        return n % 2 == 1 ? a[n / 2] : (a[n / 2 - 1] + a[n / 2]) / 2.0;
    }

    @Override
    public int size() {
        return values.size();
    }
}
