package fishpond.sim;

import fishpond.f1.EnergyStep;
import fishpond.f1.FarmSchedule;

/** Replays a farm schedule, or a controller, on the continuous model with the shared battery. */
public final class FarmEvaluator {

    /** Chooses the aerators for one slot from the state measured at its start. */
    @FunctionalInterface
    public interface SlotDecider {
        boolean[] decide(int slot, double[] oxygenMgL, double batteryKwh);
    }

    private final Farm farm;

    public FarmEvaluator(Farm farm) {
        this.farm = farm;
    }

    /** Open loop: the whole day's schedule is fixed in advance. */
    public FarmDayResult evaluate(DiscretizedFarmDayModel model, FarmSchedule s,
            double[] initialOxygenMgL, double initialBatteryKwh) {
        int n = model.tanks();
        return evaluate(model, (slot, oxygen, battery) -> {
            boolean[] on = new boolean[n];
            for (int i = 0; i < n; i++) {
                on[i] = s.on(i, slot);
            }
            return on;
        }, initialOxygenMgL, initialBatteryKwh);
    }

    /** Closed loop: {@code decider} sees the real oxygen and battery before every slot. */
    public FarmDayResult evaluate(DiscretizedFarmDayModel model, SlotDecider decider,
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
            boolean[] decision = decider.decide(t, o.clone(), b);
            int running = 0;
            for (int i = 0; i < n; i++) {
                boolean on = decision[i];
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
