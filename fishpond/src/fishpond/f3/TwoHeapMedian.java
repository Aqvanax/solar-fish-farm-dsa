package fishpond.f3;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * CORE — sliding median with a max-heap and a min-heap plus lazy deletion,
 * amortised O(log h) per value, h = values stored in the heaps (at least the window).
 *
 * <p>{@code low} (max-heap) holds the smaller half, {@code high} (min-heap)
 * the larger half; {@code low} has the same count as {@code high} or one more,
 * so the median sits on the heap tops. A heap cannot remove an element from the
 * middle cheaply, so a value leaving the window is only written down in
 * {@code pending}; it is thrown away when it reaches a top. The sizes below
 * count only live values. Invariant after every public call: neither top is a
 * pending value.
 */
public final class TwoHeapMedian implements SlidingMedian {

    private final int window;
    private final double[] ring;
    private final PriorityQueue<Double> low = new PriorityQueue<>(Collections.reverseOrder());
    private final PriorityQueue<Double> high = new PriorityQueue<>();
    private final Map<Double, Integer> pending = new HashMap<>();
    private int lowSize;
    private int highSize;
    private long added;

    public TwoHeapMedian(int windowSize) {
        if (windowSize < 1) {
            throw new IllegalArgumentException("window must be >= 1");
        }
        this.window = windowSize;
        this.ring = new double[windowSize];
    }

    @Override
    public void add(double raw) {
        // -0.0 == 0.0 for <=, but they are different Double keys in pending and in the
        // heaps' order, so a 0.0 could be counted in the wrong heap. Store one zero only.
        double value = raw + 0.0;
        int slot = (int) (added % window);
        boolean full = added >= window;
        double leaving = ring[slot];
        ring[slot] = value;
        added++;

        if (lowSize == 0 || value <= low.peek()) {
            low.add(value);
            lowSize++;
        } else {
            high.add(value);
            highSize++;
        }
        rebalance();
        if (full) {
            remove(leaving);
        }
    }

    @Override
    public double median() {
        if (added == 0) {
            throw new IllegalStateException("empty window");
        }
        if (lowSize == highSize) {
            return (low.peek() + high.peek()) / 2.0;
        }
        return low.peek();
    }

    @Override
    public int size() {
        return lowSize + highSize;
    }

    private void remove(double value) {
        pending.merge(value, 1, Integer::sum);
        // Every value in high is >= low's top, so a value <= that top is counted in low.
        if (value <= low.peek()) {
            lowSize--;
            prune(low);
        } else {
            highSize--;
            prune(high);
        }
        rebalance();
    }

    private void rebalance() {
        if (lowSize > highSize + 1) {
            high.add(low.poll());
            lowSize--;
            highSize++;
            prune(low);
        } else if (lowSize < highSize) {
            low.add(high.poll());
            highSize--;
            lowSize++;
            prune(high);
        }
    }

    /** Throws away pending values sitting on the top of {@code heap}. */
    private void prune(PriorityQueue<Double> heap) {
        while (!heap.isEmpty()) {
            Integer count = pending.get(heap.peek());
            if (count == null) {
                return;
            }
            if (count == 1) {
                pending.remove(heap.peek());
            } else {
                pending.put(heap.peek(), count - 1);
            }
            heap.poll();
        }
    }
}
