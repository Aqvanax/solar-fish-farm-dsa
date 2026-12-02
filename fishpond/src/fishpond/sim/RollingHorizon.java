package fishpond.sim;

import fishpond.f1.MultiTankScheduler;

/**
 * Receding-horizon control: before every slot, round the measured oxygen down
 * to a level, plan the rest of the day on the forecast with any farm
 * scheduler, and run only the first slot of that plan. The plan made at 00:00
 * is open loop and inherits every forecast error; re-planning from the
 * measurement cancels the error of the slots already run. With T slots it
 * calls the scheduler T times a day on shrinking windows.
 */
public final class RollingHorizon implements FarmEvaluator.SlotDecider {

    private final DiscretizedFarmDayModel forecast;
    private final MultiTankScheduler scheduler;

    public RollingHorizon(DiscretizedFarmDayModel forecast, MultiTankScheduler scheduler) {
        this.forecast = forecast;
        this.scheduler = scheduler;
    }

    @Override
    public boolean[] decide(int slot, double[] oxygenMgL, double batteryKwh) {
        int n = forecast.tanks();
        if (oxygenMgL.length != n) {
            throw new IllegalArgumentException("need one oxygen reading per tank (" + n + ")");
        }
        int[] levels = new int[n];
        for (int i = 0; i < n; i++) {
            levels[i] = forecast.levelAtOrBelow(oxygenMgL[i]);
        }
        TruncatedFarmDayModel rest = new TruncatedFarmDayModel(forecast, slot, forecast.slots() - slot, levels,
                batteryKwh);
        boolean[][] plan = scheduler.plan(rest).on();
        boolean[] first = new boolean[n];
        for (int i = 0; i < n; i++) {
            first[i] = plan[i][0];
        }
        return first;
    }
}
