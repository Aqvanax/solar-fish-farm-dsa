package fishpond.f3;

import java.util.ArrayDeque;

/**
 * CORE — sliding max/min with monotonic deques, amortised O(1) per value.
 *
 * <p>Each deque holds positions (not values) of the window, oldest at the
 * front. The max deque keeps values strictly decreasing from front to back: a
 * new value pops every older value that is &lt;= it, because those can never
 * be the max again while the new one is in the window. So the max is always at
 * the front. The min deque is the mirror. Every position is pushed once and
 * popped at most once, hence amortised O(1).
 */
public final class MonotonicDequeExtremes implements SlidingExtremes {

    private final int window;
    private final double[] ring;
    private final ArrayDeque<Long> maxDeque = new ArrayDeque<>();
    private final ArrayDeque<Long> minDeque = new ArrayDeque<>();
    private long added;

    public MonotonicDequeExtremes(int windowSize) {
        if (windowSize < 1) {
            throw new IllegalArgumentException("window must be >= 1");
        }
        this.window = windowSize;
        this.ring = new double[windowSize];
    }

    @Override
    public void add(double value) {
        long position = added++;
        long oldestKept = position - window + 1;
        // Drop positions that slid out before comparing, so every value read is still in the ring.
        evictBefore(maxDeque, oldestKept);
        evictBefore(minDeque, oldestKept);
        ring[(int) (position % window)] = value;
        while (!maxDeque.isEmpty() && valueAt(maxDeque.peekLast()) <= value) {
            maxDeque.pollLast();
        }
        maxDeque.addLast(position);
        while (!minDeque.isEmpty() && valueAt(minDeque.peekLast()) >= value) {
            minDeque.pollLast();
        }
        minDeque.addLast(position);
    }

    @Override
    public double max() {
        requireNotEmpty();
        return valueAt(maxDeque.peekFirst());
    }

    @Override
    public double min() {
        requireNotEmpty();
        return valueAt(minDeque.peekFirst());
    }

    @Override
    public int size() {
        return (int) Math.min(added, window);
    }

    private double valueAt(long position) {
        return ring[(int) (position % window)];
    }

    private static void evictBefore(ArrayDeque<Long> deque, long oldestKept) {
        while (!deque.isEmpty() && deque.peekFirst() < oldestKept) {
            deque.pollFirst();
        }
    }

    private void requireNotEmpty() {
        if (added == 0) {
            throw new IllegalStateException("empty window");
        }
    }
}
