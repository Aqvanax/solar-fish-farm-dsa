package fishpond.baseline;

import fishpond.f3.SlidingExtremes;
import java.util.ArrayDeque;

/** Baseline: keeps the window and rescans it on every query, O(w). */
public final class RescanExtremes implements SlidingExtremes {

    private final int window;
    private final ArrayDeque<Double> values = new ArrayDeque<>();

    public RescanExtremes(int window) {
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
    public double max() {
        if (values.isEmpty()) {
            throw new IllegalStateException("empty window");
        }
        double m = Double.NEGATIVE_INFINITY;
        for (double v : values) {
            m = Math.max(m, v);
        }
        return m;
    }

    @Override
    public double min() {
        if (values.isEmpty()) {
            throw new IllegalStateException("empty window");
        }
        double m = Double.POSITIVE_INFINITY;
        for (double v : values) {
            m = Math.min(m, v);
        }
        return m;
    }

    @Override
    public int size() {
        return values.size();
    }
}
