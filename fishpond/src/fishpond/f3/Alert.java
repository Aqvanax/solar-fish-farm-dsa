package fishpond.f3;

/**
 * One raised alarm. {@code rescueMinutes} = minutes before oxygen would drop
 * below the threshold if the aerator stayed off from now (the F1 urgency);
 * the farmer looks at the smallest first.
 */
public record Alert(int tank, int minute, int tier, Kind kind, int rescueMinutes) {

    /** Brief, F3 fault table. */
    public enum Kind {
        /** Tier 1: oxygen itself is below the threshold. */
        LOW_OXYGEN,
        /** Tier 3, aerator draws no power while planned on: urgent, with rescue time. */
        AERATOR_FAILED,
        /** Tier 3, power normal, residual drifts slowly and steadily: "check the sensor". */
        SENSOR_DRIFT,
        /** Tier 3, power normal, oxygen falls fast: cause unknown, someone must go and look. */
        FAST_DROP_UNKNOWN
    }

    public boolean urgent() {
        return kind != Kind.SENSOR_DRIFT;
    }
}
