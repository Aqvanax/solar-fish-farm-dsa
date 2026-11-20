package fishpond.sim;

import java.util.List;

/**
 * Every number the simulation uses, in one place, each tagged with where it
 * comes from. Tags: [SRC:x] = from source x (see docs/PARAMETERS.md),
 * [DERIVED] = computed from sourced numbers, [ASSUMED] = scenario choice,
 * varied in the sensitivity experiments.
 */
public record ModelParams(
        // --- farm layout ---
        int tankCount,                 // [ASSUMED] brief: 4 tanks
        double tankVolumeM3,           // [SRC:FAO] smallest tilapia tank size, 10 m3
        int cycleDays,                 // [DERIVED] 6 months, inside FAO's 5-8
        int staggerDays,               // [DERIVED] cycleDays / tankCount
        // --- fish ---
        int fishPerTank,               // [DERIVED] 10 m3 * 60 kg/m3 / 0.5 kg
        double stockingWeightG,        // [SRC:FAO-T28] top of fingerling band 5-20 g
        double harvestWeightG,         // [SRC:FAO] 400-500 g, midpoint
        double densityCapKgPerM3,      // [SRC:FAO] RAS 60-120 kg/m3, lowest
        double respirationA,           // [DERIVED:KOREA99] mg O2/kg/h at 20 C = A * W^b
        double respirationB,           // [DERIVED:KOREA99]
        double respirationQ10,         // [SRC:JTB22] Q10 = 1.79 (18-38 C)
        double sdaPeakFactor,          // [ASSUMED] respiration x this right after a meal; ROSS92 saw up to 2.4x
        double digestionHours,         // [ASSUMED] SDA decays to zero over this; NCRAC: stomach refills in 4-5 h
        List<Double> mealHours,        // [ASSUMED] 2 meals/day (FAO-T28), 6 h apart, both in daylight
        double feedProteinFraction,    // [SRC:NCRAC] 28-32 % protein for grow-out
        // --- water quality ---
        double oxygenThresholdMgL,     // [SRC:NCRAC] keep DO above 5 ppm for best growth
        double oxygenCriticalMgL,      // [SRC:NCRAC] stop feeding below 3 ppm
        double passiveReaerationPerH,  // [ASSUMED] surface + recirculation exchange when aerator off
        double waterTempLagPerH,       // [ASSUMED] k of Newton cooling, covered tank
        double biofilterRemovalPerH,   // [ASSUMED] TAN fraction removed per hour while biofilter pump runs
        // --- equipment ---
        double aeratorKw,              // [DERIVED] sized from peak demand, see docs/PARAMETERS.md
        double aeratorSaeKgPerKwh,     // [SRC:BOYD] SAE range 0.5-2.0 kg O2/kWh
        double aerationTheta,          // standard temperature correction for oxygen transfer, 1.024
        double biofilterPumpKw,        // [ASSUMED]
        double exchangePumpKw,         // [ASSUMED]
        // --- energy ---
        double panelAreaM2,            // [ASSUMED] mean day yields ~ all aerators running 24 h (33.5 vs 35.5 kWh)
        double panelEfficiency,        // [SRC:PANEL] mono panels 19-21 % (conservative end)
        double performanceRatio,       // [ASSUMED] wiring, inverter, heat losses
        double batteryCapacityKwh,     // [ASSUMED]
        double batteryUsableFraction,  // [ASSUMED] depth of discharge kept for battery life
        double batteryRoundTrip,       // [SRC:VICTRON] LFP round trip 92 %
        double reserveHours) {         // [ASSUMED] brief: aerators of all tanks run L hours on battery alone

    public static ModelParams defaults() {
        return new ModelParams(
                4, 10.0, 180, 45,
                1200, 20.0, 450.0, 60.0,
                505.6, -0.3325, 1.79,
                1.5, 6.0, List.of(8.0, 14.0), 0.30,
                5.0, 3.0, 0.10, 0.05, 0.5,
                0.37, 1.5, 1.024, 0.25, 0.25,
                40.0, 0.20, 0.80, 15.0, 0.90, 0.92, 3.0);
    }

    /** Copy with a different oxygen threshold (used for infeasible-day tests). */
    public ModelParams withOxygenThreshold(double mgL) {
        return new ModelParams(tankCount, tankVolumeM3, cycleDays, staggerDays, fishPerTank,
                stockingWeightG, harvestWeightG, densityCapKgPerM3, respirationA, respirationB,
                respirationQ10, sdaPeakFactor, digestionHours, mealHours, feedProteinFraction,
                mgL, oxygenCriticalMgL, passiveReaerationPerH, waterTempLagPerH,
                biofilterRemovalPerH, aeratorKw, aeratorSaeKgPerKwh, aerationTheta,
                biofilterPumpKw, exchangePumpKw, panelAreaM2, panelEfficiency, performanceRatio,
                batteryCapacityKwh, batteryUsableFraction, batteryRoundTrip, reserveHours);
    }

    /**
     * Same farm design scaled to {@code tanks} tanks: stocking stays evenly
     * staggered, and panel area and battery grow in proportion.
     */
    public ModelParams scaledTo(int tanks) {
        if (tanks < 1) {
            throw new IllegalArgumentException("need at least one tank");
        }
        double k = (double) tanks / tankCount;
        return new ModelParams(tanks, tankVolumeM3, cycleDays, Math.max(1, cycleDays / tanks),
                fishPerTank, stockingWeightG, harvestWeightG, densityCapKgPerM3, respirationA,
                respirationB, respirationQ10, sdaPeakFactor, digestionHours, mealHours,
                feedProteinFraction, oxygenThresholdMgL, oxygenCriticalMgL, passiveReaerationPerH,
                waterTempLagPerH, biofilterRemovalPerH, aeratorKw, aeratorSaeKgPerKwh,
                aerationTheta, biofilterPumpKw, exchangePumpKw, panelAreaM2 * k, panelEfficiency,
                performanceRatio, batteryCapacityKwh * k, batteryUsableFraction, batteryRoundTrip,
                reserveHours);
    }

    /** One-way battery efficiency, so charge * discharge = round trip. */
    public double batteryOneWay() {
        return Math.sqrt(batteryRoundTrip);
    }

    /** Energy the battery must keep for all aerators to run {@link #reserveHours}. */
    public double reserveKwh() {
        return tankCount * aeratorKw * reserveHours / batteryOneWay();
    }

    public double usableCapacityKwh() {
        return batteryCapacityKwh * batteryUsableFraction;
    }
}
