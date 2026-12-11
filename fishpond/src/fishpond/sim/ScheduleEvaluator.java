package fishpond.sim;

import fishpond.f1.EnergyStep;
import fishpond.f1.TankSchedule;

/**
 * Replays a schedule on the continuous model (not the discretised one), so
 * every strategy is scored the same way, including the rounding error of a
 * planner that planned on coarse levels.
 */
public final class ScheduleEvaluator {

    private final Farm farm;

    public ScheduleEvaluator(Farm farm) {
        this.farm = farm;
    }

    public TankDayResult evaluate(TankDay day, TankSchedule schedule, double initialOxygenMgL,
            double initialBatteryKwh) {
        if (schedule.slots() != day.slots()) {
            throw new IllegalArgumentException(
                    "schedule has " + schedule.slots() + " slots, day has " + day.slots());
        }
        ModelParams p = farm.params();
        EnergyModel energy = farm.tankEnergyModel();
        int slots = day.slots();
        double[] oxygenEnd = new double[slots];
        double[] batteryEnd = new double[slots];
        double[] minute = new double[TankPhysics.SUBSTEPS_PER_SLOT];
        double minuteHours = day.slotHours() / TankPhysics.SUBSTEPS_PER_SLOT;

        double oxygen = initialOxygenMgL;
        double battery = initialBatteryKwh;
        double gridKwh = 0;
        double cost = 0;
        double minutesBelow = 0;
        double minOxygen = oxygen;
        for (int t = 0; t < slots; t++) {
            boolean on = schedule.on(t);
            oxygen = SlotIntegrator.integrate(farm.physics(), day, t, oxygen, on, minute);
            for (double o : minute) {
                if (o < p.oxygenThresholdMgL()) {
                    minutesBelow += minuteHours * 60.0;
                }
                minOxygen = Math.min(minOxygen, o);
            }
            double load = on ? p.aeratorKw() * day.slotHours() : 0.0;
            EnergyStep e = energy.step(battery, day.solarKwh()[t], load, day.priceVnd()[t]);
            battery = e.nextBatteryKwh();
            gridKwh += e.gridKwh();
            cost += e.costVnd();
            oxygenEnd[t] = oxygen;
            batteryEnd[t] = battery;
        }
        return new TankDayResult(gridKwh, cost, minutesBelow, minOxygen, oxygenEnd, batteryEnd);
    }
}
