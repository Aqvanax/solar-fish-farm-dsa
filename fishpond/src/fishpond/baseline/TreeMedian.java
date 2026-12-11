package fishpond.baseline;

import fishpond.f3.SlidingMedian;
import java.util.ArrayDeque;
import java.util.TreeMap;

/**
 * Baseline: the two-heap median with each heap replaced by a balanced binary
 * search tree (Java's TreeMap, a red-black tree; an AVL tree gives the same
 * bounds). A tree can delete any value in O(log w), so a value leaving the
 * window is removed at once instead of waiting at a heap top (no lazy
 * deletion). Each tree maps a value to how many times it is in the window.
 */
public final class TreeMedian implements SlidingMedian {

    private final int window;
    private final ArrayDeque<Double> values = new ArrayDeque<>();
    /** Smaller half; its largest value is the lower median. */
    private final TreeMap<Double, Integer> low = new TreeMap<>();
    /** Larger half. */
    private final TreeMap<Double, Integer> high = new TreeMap<>();
    private int lowSize;
    private int highSize;

    public TreeMedian(int window) {
        if (window < 1) {
            throw new IllegalArgumentException("window must be >= 1");
        }
        this.window = window;
    }

    @Override
    public void add(double value) {
        values.addLast(value);
        if (lowSize == 0 || value <= low.lastKey()) {
            put(low, value);
            lowSize++;
        } else {
            put(high, value);
            highSize++;
        }
        if (values.size() > window) {
            double old = values.removeFirst();
            if (low.containsKey(old)) {
                take(low, old);
                lowSize--;
            } else {
                take(high, old);
                highSize--;
            }
        }
        rebalance();
    }

    @Override
    public double median() {
        if (values.isEmpty()) {
            throw new IllegalStateException("empty window");
        }
        return lowSize > highSize ? low.lastKey() : (low.lastKey() + high.firstKey()) / 2.0;
    }

    @Override
    public int size() {
        return values.size();
    }

    /** Keeps lowSize == highSize or lowSize == highSize + 1. */
    private void rebalance() {
        while (lowSize > highSize + 1) {
            double v = low.lastKey();
            take(low, v);
            put(high, v);
            lowSize--;
            highSize++;
        }
        while (highSize > lowSize) {
            double v = high.firstKey();
            take(high, v);
            put(low, v);
            highSize--;
            lowSize++;
        }
    }

    private static void put(TreeMap<Double, Integer> tree, double v) {
        tree.merge(v, 1, Integer::sum);
    }

    private static void take(TreeMap<Double, Integer> tree, double v) {
        tree.merge(v, -1, (a, b) -> a + b == 0 ? null : a + b);
    }
}
