package fishpond.f3;

/**
 * Max and min of the last {@code w} values added (fewer while warming up).
 *
 * <p>Contract type (Claude). Implementations: {@link MonotonicDequeExtremes}
 * (student), an O(w) rescan baseline (Claude).
 */
public interface SlidingExtremes {

    void add(double value);

    /** @throws IllegalStateException if nothing has been added yet */
    double max();

    /** @throws IllegalStateException if nothing has been added yet */
    double min();

    /** Number of values currently in the window (at most w). */
    int size();
}
