package fishpond.f2;

/**
 * Result of placing pumps into free solar slots.
 *
 * <p>{@code runs[j][t]} is true when job j runs for free in slot t.
 * {@code freeSlotsUsed} is the total number of true cells. Slots a job still
 * needs beyond what it got must run on battery or grid.
 *
 * <p>Contract type (Claude).
 */
public record PumpAssignment(boolean[][] runs, int freeSlotsUsed) {
}
