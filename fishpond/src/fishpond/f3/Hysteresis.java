package fishpond.f3;

/**
 * CORE — alarm with two thresholds so a reading hovering near one line does
 * not flip the alarm on and off. For {@link Direction#LOW} (e.g. oxygen):
 * raise when value &lt;= raiseAt, clear only when value &gt;= clearAt, where
 * clearAt &gt; raiseAt. {@link Direction#HIGH} (e.g. ammonia) is the mirror.
 *
 * <p>A two-state machine: O(1) time and memory per reading.
 */
public final class Hysteresis {

    public enum Direction { LOW, HIGH }

    private final Direction direction;
    private final double raiseAt;
    private final double clearAt;
    private boolean alarm;

    public Hysteresis(Direction direction, double raiseAt, double clearAt) {
        if (direction == null) {
            throw new IllegalArgumentException("direction is required");
        }
        boolean gapOnSafeSide = direction == Direction.LOW ? clearAt > raiseAt : clearAt < raiseAt;
        if (!gapOnSafeSide) {
            throw new IllegalArgumentException("for " + direction + " alarms clearAt (" + clearAt
                    + ") must be on the safe side of raiseAt (" + raiseAt + ")");
        }
        this.direction = direction;
        this.raiseAt = raiseAt;
        this.clearAt = clearAt;
    }

    /** Feeds one reading; returns whether the alarm is on afterwards. */
    public boolean update(double value) {
        if (!alarm && pastRaise(value)) {
            alarm = true;
        } else if (alarm && pastClear(value)) {
            alarm = false;
        }
        return alarm;
    }

    public boolean isAlarm() {
        return alarm;
    }

    private boolean pastRaise(double value) {
        return direction == Direction.LOW ? value <= raiseAt : value >= raiseAt;
    }

    private boolean pastClear(double value) {
        return direction == Direction.LOW ? value >= clearAt : value <= clearAt;
    }
}
