package fishpond.sim;

import fishpond.f1.EnergyStep;
import fishpond.f1.FarmSchedule;

/** Replays a farm schedule on the continuous model with the shared battery. */
public final class FarmEvaluator {

    private final Farm farm;

    public FarmEvaluator(Farm farm) {
        this.farm = farm;
    }

    public FarmDayResult evaluate(DiscretizedFarmDayModel model, FarmSchedule s,
            double[] initialOxygenMgL, double initialBatteryKwh) {
        int n = model.tanks();
        int slots = model.slots();
        ModelParams p = farm.params();
        EnergyModel energy = farm.farmEnergyModel();
        double[][] oxygen = new double[n][slots];
        double[] battery = new double[slots];
        double[] minutesBelow = new double[n];
        double[] minute = new double[TankPhysics.SUBSTEPS_PER_SLOT];
        double minuteLen = Farm.SLOT_HOURS * 60.0 / TankPhysics.SUBSTEPS_PER_SLOT;

        double[] o = initialOxygenMgL.clone();
        double b = initialBatteryKwh;
        double grid = 0;
        double cost = 0;
        for (int t = 0; t < slots; t++) {
            int running = 0;
            for (int i = 0; i < n; i++) {
                boolean on = s.on(i, t);
                running += on ? 1 : 0;
                o[i] = SlotIntegrator.integrate(farm.physics(), model.tankDay(i), t, o[i], on, minute);
                for (double m : minute) {
                    if (m < p.oxygenThresholdMgL()) {
                        minutesBelow[i] += minuteLen;
                    }
                }
                oxygen[i][t] = o[i];
            }
            EnergyStep e = energy.step(b, model.solarKwh(t), running * model.aeratorKwhPerSlot(),
                    model.priceVndPerKwh(t));
            b = e.nextBatteryKwh();
            grid += e.gridKwh();
            cost += e.costVnd();
            battery[t] = b;
        }
        return new FarmDayResult(grid, cost, minutesBelow, oxygen, battery);
    }
}
