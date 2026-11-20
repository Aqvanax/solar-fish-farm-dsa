package fishpond.sim;

/**
 * Score of a farm schedule on the continuous model.
 *
 * @param minutesBelowThreshold per tank
 * @param oxygenEndOfSlot       [tank][slot], mg/L
 * @param batteryEndOfSlot      [slot], kWh
 */
public record FarmDayResult(
        double gridKwh,
        double costVnd,
        double[] minutesBelowThreshold,
        double[][] oxygenEndOfSlot,
        double[] batteryEndOfSlot) {

    public double totalMinutesBelow() {
        double sum = 0;
        for (double m : minutesBelowThreshold) {
            sum += m;
        }
        return sum;
    }
}
