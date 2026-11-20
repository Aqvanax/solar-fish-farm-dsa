package fishpond.sim;

/**
 * Continuous water-quality equations for one tank, integrated with 1-minute
 * Euler steps. Units: mg/L, hours, degrees C.
 *
 * <pre>
 * dO/dt = aeration + passive - respiration
 *   aeration    = SAE * P * 1000 / V * (Cs(T) - O) / Cs(20) * theta^(T - 20)   (aerator on)
 *   passive     = kPassive * (Cs(T) - O)
 *   respiration = biomass * R(W, T) * sda(sinceMeal) / (1000 * V)
 *   R(W, T)     = A * W^b * Q10^((T - 20) / 10)        mg O2 per kg fish per hour
 *   sda(s)      = 1 + (peak - 1) * (1 - s / digestion)  for s &lt; digestion, else 1
 * dTw/dt = k * (Tair - Tw)
 * </pre>
 */
public final class TankPhysics {

    public static final int SUBSTEPS_PER_SLOT = 15;

    private final ModelParams p;
    private final double cs20;

    public TankPhysics(ModelParams p) {
        this.p = p;
        this.cs20 = OxygenSaturation.mgPerL(20.0);
    }

    /** Respiration in mg O2 per kg fish per hour. */
    public double respirationPerKg(double weightG, double waterTempC) {
        return p.respirationA() * Math.pow(weightG, p.respirationB())
                * Math.pow(p.respirationQ10(), (waterTempC - 20.0) / 10.0);
    }

    /** Multiplier on respiration h hours after the last meal (Infinity = no meal yet). */
    public double sdaFactor(double hoursSinceMeal) {
        if (hoursSinceMeal < 0 || hoursSinceMeal >= p.digestionHours()) {
            return 1.0;
        }
        return 1.0 + (p.sdaPeakFactor() - 1.0) * (1.0 - hoursSinceMeal / p.digestionHours());
    }

    /** dO/dt in mg/L per hour. */
    public double oxygenRate(double oxygen, double waterTempC, double biomassKg, double weightG,
            double hoursSinceMeal, boolean aeratorOn) {
        double cs = OxygenSaturation.mgPerL(waterTempC);
        double deficit = Math.max(0.0, cs - oxygen);
        double aeration = 0.0;
        if (aeratorOn) {
            aeration = p.aeratorSaeKgPerKwh() * p.aeratorKw() * 1000.0 / p.tankVolumeM3()
                    * deficit / cs20 * Math.pow(p.aerationTheta(), waterTempC - 20.0);
        }
        double passive = p.passiveReaerationPerH() * (cs - oxygen);
        double respiration = biomassKg * respirationPerKg(weightG, waterTempC)
                * sdaFactor(hoursSinceMeal) / (1000.0 * p.tankVolumeM3());
        return aeration + passive - respiration;
    }

    /** Next water temperature after {@code hours}. */
    public double nextWaterTemp(double waterTempC, double airTempC, double hours) {
        return waterTempC + p.waterTempLagPerH() * (airTempC - waterTempC) * hours;
    }
}
