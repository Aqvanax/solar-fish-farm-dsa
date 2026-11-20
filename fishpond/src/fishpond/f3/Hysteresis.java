package fishpond.f3;

/**
 * CORE — written by the student (plan: 9/12).
 *
 * <p>Alarm with two thresholds so a reading hovering near one line does not
 * flip the alarm on and off. For {@link Direction#LOW} (e.g. oxygen): raise
 * when value &lt;= raiseAt, clear only when value &gt;= clearAt, where
 * clearAt &gt; raiseAt. {@link Direction#HIGH} (e.g. ammonia) is the mirror.
 */
public final class Hysteresis {

    public enum Direction { LOW, HIGH }

    public Hysteresis(Direction direction, double raiseAt, double clearAt) {
        // TODO(student): validate the thresholds for the direction
    }

    /** Feeds one reading; returns whether the alarm is on afterwards. */
    public boolean update(double value) {
        throw new UnsupportedOperationException("TODO(student): Hysteresis.update");
    }

    public boolean isAlarm() {
        throw new UnsupportedOperationException("TODO(student): Hysteresis.isAlarm");
    }
}
