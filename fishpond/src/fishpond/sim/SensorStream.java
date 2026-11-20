package fishpond.sim;

import fishpond.f1.TankSchedule;
import java.util.Random;

/**
 * Minute-by-minute oxygen readings for one tank-day with known faults, so F3
 * can be scored against ground truth.
 *
 * <p>Sensor model, from the PRE606-A sheet: 60 s response time, treated as a
 * first-order lag (tau = 60 / 2.3 s, i.e. 90 % of a step after 60 s);
 * accuracy +/-3 %, used as 2 sigma of Gaussian noise on the reading.
 */
public final class SensorStream {

    public static final int MINUTES_PER_DAY = 24 * 60;
    private static final double LAG_KEEP = Math.exp(-60.0 / (60.0 / 2.3));

    /** Faults to inject. Minutes are 0..1439; -1 disables a fault. */
    public record Faults(int aeratorFailsAtMinute, int driftStartsAtMinute,
            double driftMgLPerHour, int spikeEveryMinutes, double dropoutProbability) {

        public static Faults none() {
            return new Faults(-1, -1, 0, 0, 0);
        }
    }

    /**
     * @param truth          real oxygen, mg/L
     * @param reading        what the sensor reports (NaN = missing reading)
     * @param expected       what the plan predicted (aerator working, no faults)
     * @param aeratorPowerKw measured aerator power (0 when off or failed)
     * @param faultActive    true from the minute any fault starts
     */
    public record Trace(double[] truth, double[] reading, double[] expected,
            double[] aeratorPowerKw, boolean[] faultActive) {
    }

    private SensorStream() {
    }

    public static Trace generate(Farm farm, TankDay day, TankSchedule plan, double initialOxygenMgL,
            Faults faults, double relativeAccuracy, long seed) {
        Random rnd = new Random(seed);
        int perSlot = TankPhysics.SUBSTEPS_PER_SLOT;
        double dt = day.slotHours() / perSlot;
        double[] truth = new double[MINUTES_PER_DAY];
        double[] expected = new double[MINUTES_PER_DAY];
        double[] reading = new double[MINUTES_PER_DAY];
        double[] power = new double[MINUTES_PER_DAY];
        boolean[] active = new boolean[MINUTES_PER_DAY];

        double real = initialOxygenMgL;
        double predicted = initialOxygenMgL;
        double sensed = initialOxygenMgL;
        for (int m = 0; m < MINUTES_PER_DAY; m++) {
            int slot = m / perSlot;
            double sinceMeal = day.hoursSinceMeal()[slot] + (m % perSlot) * dt;
            double water = day.waterTempC()[slot];
            boolean planned = plan.on(slot);
            boolean failed = faults.aeratorFailsAtMinute() >= 0 && m >= faults.aeratorFailsAtMinute();
            boolean working = planned && !failed;

            real = Math.max(0, real + dt * farm.physics().oxygenRate(real, water, day.biomassKg(),
                    day.weightG(), sinceMeal, working));
            predicted = Math.max(0, predicted + dt * farm.physics().oxygenRate(predicted, water,
                    day.biomassKg(), day.weightG(), sinceMeal, planned));

            sensed = LAG_KEEP * sensed + (1 - LAG_KEEP) * real;
            double value = sensed;
            boolean drifting = faults.driftStartsAtMinute() >= 0 && m >= faults.driftStartsAtMinute();
            if (drifting) {
                value -= faults.driftMgLPerHour() * (m - faults.driftStartsAtMinute()) / 60.0;
            }
            value += rnd.nextGaussian() * relativeAccuracy / 2.0 * Math.max(value, 0.1);
            if (faults.spikeEveryMinutes() > 0 && m > 0 && m % faults.spikeEveryMinutes() == 0) {
                value += (rnd.nextBoolean() ? 1 : -1) * 3.0;
            }
            if (rnd.nextDouble() < faults.dropoutProbability()) {
                value = Double.NaN;
            }

            truth[m] = real;
            expected[m] = predicted;
            reading[m] = value;
            power[m] = working ? farm.params().aeratorKw() : 0.0;
            active[m] = failed || drifting;
        }
        return new Trace(truth, reading, expected, power, active);
    }
}
