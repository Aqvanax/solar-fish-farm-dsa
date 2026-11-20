package fishpond.f3;

/**
 * Median of the last {@code w} values added (fewer while warming up).
 * With an even count, the median is the mean of the two middle values.
 *
 * <p>Contract type (Claude). Implementations: {@link TwoHeapMedian}
 * (student), a sort-the-window baseline (Claude).
 */
public interface SlidingMedian {

    void add(double value);

    /** @throws IllegalStateException if nothing has been added yet */
    double median();

    /** Number of values currently in the window (at most w). */
    int size();
}
