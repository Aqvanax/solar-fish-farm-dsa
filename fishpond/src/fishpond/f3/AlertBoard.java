package fishpond.f3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/**
 * "Which tank first": open alerts in a priority queue ordered by urgent
 * before low, then shortest rescue time, then earliest minute. The farmer
 * gets one sorted list instead of separate messages. O(log k) per alert.
 */
public final class AlertBoard {

    public static final Comparator<Alert> ORDER = Comparator
            .comparing((Alert a) -> !a.urgent())
            .thenComparingInt(Alert::rescueMinutes)
            .thenComparingInt(Alert::minute)
            .thenComparingInt(Alert::tank);

    private final PriorityQueue<Alert> open = new PriorityQueue<>(ORDER);

    public void raise(Alert alert) {
        open.add(alert);
    }

    /** The tank to look at first, or null when nothing is open. */
    public Alert next() {
        return open.peek();
    }

    /** All open alerts, most pressing first (a copy; the board is unchanged). */
    public List<Alert> sorted() {
        PriorityQueue<Alert> copy = new PriorityQueue<>(open);
        List<Alert> list = new ArrayList<>(copy.size());
        while (!copy.isEmpty()) {
            list.add(copy.poll());
        }
        return list;
    }

    public int size() {
        return open.size();
    }
}
