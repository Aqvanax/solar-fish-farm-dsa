package fishpond.sim;

import java.time.LocalDate;

/**
 * Everything about one tank on one day that does NOT depend on decisions,
 * precomputed per slot (index 0..T-1, slot t starts at t * 15 minutes).
 *
 * @param waterTempC       water temperature at the start of each slot
 * @param solarKwh         this tank's share of solar energy during each slot
 * @param hoursSinceMeal   hours since the last meal at the start of each slot
 */
public record TankDay(
        LocalDate date,
        int tank,
        double slotHours,
        double[] airTempC,
        double[] waterTempC,
        double[] solarKwh,
        double[] priceVnd,
        double[] hoursSinceMeal,
        double weightG,
        double biomassKg,
        double dailyFeedKg) {

    public int slots() {
        return priceVnd.length;
    }
}
