package fishpond.sim;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Builds per-day inputs for the planners from the weather year and the
 * parameters. Water temperature over the whole year is simulated once here
 * because it does not depend on any decision.
 */
public final class Farm {

    public static final int SLOTS_PER_DAY = 96;
    public static final double SLOT_HOURS = 24.0 / SLOTS_PER_DAY;

    private final ModelParams params;
    private final WeatherYear weather;
    private final TankPhysics physics;
    private final FishGrowth growth;
    private final double[] waterTempByHour;

    public Farm(ModelParams params, WeatherYear weather) {
        this.params = params;
        this.weather = weather;
        this.physics = new TankPhysics(params);
        this.growth = new FishGrowth(params);
        this.waterTempByHour = simulateWaterTemp();
    }

    public static Farm loadDefault() throws IOException {
        return new Farm(ModelParams.defaults(), WeatherYear.load(WeatherYear.DEFAULT_FILE));
    }

    public static Farm load(Path weatherFile, ModelParams params) throws IOException {
        return new Farm(params, WeatherYear.load(weatherFile));
    }

    /**
     * The same farm with the persistence forecast: each day gets the previous
     * day's weather (and the water temperature that follows from it). The
     * first day of the file has no forecast.
     */
    public Farm persistenceForecast() {
        return new Farm(params, weather.shiftedByDays(1));
    }

    /**
     * The same farm planned against a stricter oxygen line (threshold + margin).
     * Oxygen is rounded down, so plans are safe without one when the weather
     * is known; a margin buys slack against forecast error.
     */
    public Farm withPlanningMargin(double marginMgL) {
        if (marginMgL < 0) {
            throw new IllegalArgumentException("margin must be >= 0");
        }
        return marginMgL == 0 ? this
                : new Farm(params.withOxygenThreshold(params.oxygenThresholdMgL() + marginMgL), weather);
    }

    public ModelParams params() {
        return params;
    }

    public TankPhysics physics() {
        return physics;
    }

    public FishGrowth growth() {
        return growth;
    }

    public TankDay tankDay(LocalDate date, int tank) {
        if (tank < 0 || tank >= params.tankCount()) {
            throw new IllegalArgumentException("tank " + tank + " out of range");
        }
        int firstHour = weather.hourIndex(date);
        int cycleDay = growth.cycleDay(tank, date.getDayOfYear() - 1);
        double panelShareM2 = params.panelAreaM2() / params.tankCount();

        double[] air = new double[SLOTS_PER_DAY];
        double[] water = new double[SLOTS_PER_DAY];
        double[] solar = new double[SLOTS_PER_DAY];
        double[] price = new double[SLOTS_PER_DAY];
        double[] sinceMeal = new double[SLOTS_PER_DAY];
        for (int t = 0; t < SLOTS_PER_DAY; t++) {
            double hourOfDay = t * SLOT_HOURS;
            int hour = firstHour + (int) hourOfDay;
            double frac = hourOfDay - (int) hourOfDay;
            air[t] = lerp(weather.airTempAtHour(hour), weather.airTempAtHour(hour + 1), frac);
            water[t] = lerp(waterAt(hour), waterAt(hour + 1), frac);
            solar[t] = weather.radiationDuringHour(hour) * panelShareM2
                    * params.panelEfficiency() * params.performanceRatio() * SLOT_HOURS / 1000.0;
            price[t] = EvnTariff.priceAt(date, LocalTime.of((int) hourOfDay, (t % 4) * 15));
            sinceMeal[t] = hoursSinceMeal(hourOfDay, params.mealHours());
        }
        return new TankDay(date, tank, SLOT_HOURS, air, water, solar, price, sinceMeal,
                growth.weightG(cycleDay), growth.biomassKg(cycleDay), growth.dailyFeedKg(cycleDay));
    }

    /** Energy rule for one tank's share of the shared battery. */
    public EnergyModel tankEnergyModel() {
        int n = params.tankCount();
        return new EnergyModel(params.usableCapacityKwh() / n, params.reserveKwh() / n,
                params.batteryOneWay());
    }

    /** Energy rule for the whole shared battery. */
    public EnergyModel farmEnergyModel() {
        return new EnergyModel(params.usableCapacityKwh(), params.reserveKwh(), params.batteryOneWay());
    }

    private static double hoursSinceMeal(double hourOfDay, List<Double> meals) {
        double best = Double.POSITIVE_INFINITY;
        for (double meal : meals) {
            double since = hourOfDay >= meal ? hourOfDay - meal : hourOfDay + 24.0 - meal;
            best = Math.min(best, since);
        }
        return best;
    }

    private double waterAt(int hour) {
        return waterTempByHour[Math.max(0, Math.min(waterTempByHour.length - 1, hour))];
    }

    private double[] simulateWaterTemp() {
        double[] out = new double[weather.hours()];
        out[0] = weather.airTempAtHour(0);
        for (int h = 1; h < out.length; h++) {
            out[h] = physics.nextWaterTemp(out[h - 1], weather.airTempAtHour(h - 1), 1.0);
        }
        return out;
    }

    private static double lerp(double a, double b, double frac) {
        return a + (b - a) * frac;
    }
}
