package fishpond.sim;

import fishpond.f1.EnergyStep;

/**
 * The fixed battery rule for one slot: solar feeds the load first, surplus
 * charges the battery (lost once full), a deficit is drawn from the battery
 * down to the reserve, and the rest is bought from the grid.
 */
public record EnergyModel(double capacityKwh, double reserveKwh, double oneWayEfficiency) {

    public EnergyStep step(double batteryKwh, double solarKwh, double loadKwh, double priceVnd) {
        double net = solarKwh - loadKwh;
        if (net >= 0) {
            double charged = Math.min(net * oneWayEfficiency, Math.max(0, capacityKwh - batteryKwh));
            return new EnergyStep(batteryKwh + charged, 0.0, 0.0);
        }
        double deficit = -net;
        double deliverable = Math.max(0, batteryKwh - reserveKwh) * oneWayEfficiency;
        double fromBattery = Math.min(deficit, deliverable);
        double grid = deficit - fromBattery;
        return new EnergyStep(batteryKwh - fromBattery / oneWayEfficiency, grid, grid * priceVnd);
    }
}
