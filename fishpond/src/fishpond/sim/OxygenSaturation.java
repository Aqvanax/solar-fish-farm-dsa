package fishpond.sim;

/**
 * Dissolved-oxygen saturation of fresh water at 1 atm.
 *
 * <p>Garcia &amp; Gordon (1992) fit of the Benson &amp; Krause data
 * ("garcia-benson" in LakeMetabolizer), converted from mL/L to mg/L with the
 * USGS factor 1.42905. Gives about 9.09 mg/L at 20 C and 7.56 at 30 C.
 */
public final class OxygenSaturation {

    private static final double MG_PER_ML = 1.42905;

    private OxygenSaturation() {
    }

    public static double mgPerL(double waterTempC) {
        double ts = Math.log((298.15 - waterTempC) / (273.15 + waterTempC));
        double lnC = 2.00907
                + 3.22014 * ts
                + 4.05010 * ts * ts
                + 4.94457 * Math.pow(ts, 3)
                - 0.256847 * Math.pow(ts, 4)
                + 3.88767 * Math.pow(ts, 5);
        return Math.exp(lnC) * MG_PER_ML;
    }
}
