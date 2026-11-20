package fishpond.f2;

/**
 * One pump that must run {@code slotsNeeded} slots inside [earliest, deadline]
 * (both inclusive, slot indices 0..T-1), at most once per slot.
 *
 * <p>Contract type (Claude).
 */
public record PumpJob(String name, int earliest, int deadline, int slotsNeeded) {

    public PumpJob {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("pump name is required");
        }
        if (earliest < 0 || deadline < earliest) {
            throw new IllegalArgumentException(
                    "bad window [" + earliest + ", " + deadline + "] for " + name);
        }
        if (slotsNeeded < 0 || slotsNeeded > deadline - earliest + 1) {
            throw new IllegalArgumentException(
                    name + " needs " + slotsNeeded + " slots but its window has "
                            + (deadline - earliest + 1));
        }
    }
}
