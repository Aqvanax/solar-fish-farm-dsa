package fishpond.sim;

/**
 * Score of one schedule on one tank-day, from the continuous model.
 *
 * @param oxygenEndOfSlot oxygen (mg/L) at the end of each slot, for charts
 * @param batteryEndOfSlot battery energy (kWh) at the end of each slot
 */
public record TankDayResult(
        double gridKwh,
        double costVnd,
        double minutesBelowThreshold,
        double minOxygenMgL,
        double[] oxygenEndOfSlot,
        double[] batteryEndOfSlot) {

    public double finalOxygenMgL() {
        return oxygenEndOfSlot[oxygenEndOfSlot.length - 1];
    }

    public double finalBatteryKwh() {
        return batteryEndOfSlot[batteryEndOfSlot.length - 1];
    }
}
