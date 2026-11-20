package fishpond.sim;

/**
 * Fish size and feed through a grow-out cycle.
 *
 * <p>Weight grows at a constant specific growth rate from stocking to harvest
 * weight over one cycle, then the tank is restocked. If biomass would pass the
 * density cap, the largest fish are graded out (FAO: partial harvest), which
 * here simply lowers the fish count.
 */
public final class FishGrowth {

    private final ModelParams p;
    private final double sgrPerDay;

    public FishGrowth(ModelParams p) {
        this.p = p;
        this.sgrPerDay = Math.log(p.harvestWeightG() / p.stockingWeightG()) / p.cycleDays();
    }

    /** Day inside the current cycle for a tank, 0..cycleDays-1. */
    public int cycleDay(int tank, int dayOfYear) {
        return Math.floorMod(dayOfYear + tank * p.staggerDays(), p.cycleDays());
    }

    public double weightG(int cycleDay) {
        return p.stockingWeightG() * Math.exp(sgrPerDay * cycleDay);
    }

    public double biomassKg(int cycleDay) {
        double kg = p.fishPerTank() * weightG(cycleDay) / 1000.0;
        return Math.min(kg, p.densityCapKgPerM3() * p.tankVolumeM3());
    }

    /** Daily ration as a fraction of body weight, FAO Table 28 (tanks), band midpoints. */
    public static double rationFraction(double weightG) {
        if (weightG < 20) {
            return 0.05;
        }
        if (weightG < 100) {
            return 0.035;
        }
        if (weightG < 250) {
            return 0.025;
        }
        return 0.0175;
    }

    public double dailyFeedKg(int cycleDay) {
        return biomassKg(cycleDay) * rationFraction(weightG(cycleDay));
    }

    /** TAN produced per day, Ebeling, Timmons &amp; Bisogni (2006): feed * protein * 0.092. */
    public double dailyTanKg(int cycleDay) {
        return dailyFeedKg(cycleDay) * p.feedProteinFraction() * 0.092;
    }
}
