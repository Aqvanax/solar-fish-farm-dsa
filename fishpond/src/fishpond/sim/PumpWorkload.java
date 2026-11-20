package fishpond.sim;

import fishpond.baseline.PerTankFarmScheduler;
import fishpond.baseline.SyntheticPumpJobs;
import fishpond.baseline.ThresholdScheduler;
import fishpond.f1.FarmDayModel;
import fishpond.f1.FarmSchedule;
import fishpond.f2.PumpJob;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Real-farm input for F2, for one or several days (slot index runs across days:
 * day d covers slots d*96 .. d*96+95).
 *
 * <p>Deferrable jobs per tank per day (biofilter circulation is NOT one: it runs
 * continuously, see docs/PARAMETERS.md):
 * <ul>
 *   <li>water exchange, FAO 5-10 % of volume, here 7.5 %, at {@link #EXCHANGE_FLOW_M3_PER_H}
 *       [ASSUMED], 06:00-18:00;</li>
 *   <li>bead-filter backflush, once each morning [SRC:UAPB], 1 slot, 06:00-12:00;</li>
 *   <li>bottom-drain solids flush, 1 slot, 06:00-18:00 [ASSUMED frequency].</li>
 * </ul>
 * Optionally one farm-wide panel-cleaning job (2 slots, any daylight slot in
 * the first {@link #PANEL_CLEANING_WINDOW_DAYS} days), as F3 would raise it.
 *
 * <p>Free capacity counts only solar energy that would be WASTED: the battery
 * is already full, so it cannot store it for the night.
 */
public final class PumpWorkload {

    public static final double EXCHANGE_FRACTION = 0.075;
    public static final double EXCHANGE_FLOW_M3_PER_H = 2.0;
    public static final int PANEL_CLEANING_WINDOW_DAYS = 3;
    private static final int SLOT_0600 = 24;
    private static final int SLOT_1200 = 48;
    private static final int SLOT_1800 = 72;

    private PumpWorkload() {
    }

    public static List<PumpJob> jobs(ModelParams p, int days, boolean panelCleaning) {
        int exchangeSlots = (int) Math.ceil(
                p.tankVolumeM3() * EXCHANGE_FRACTION / EXCHANGE_FLOW_M3_PER_H / Farm.SLOT_HOURS);
        List<PumpJob> jobs = new ArrayList<>();
        for (int d = 0; d < days; d++) {
            int base = d * Farm.SLOTS_PER_DAY;
            for (int i = 0; i < p.tankCount(); i++) {
                String tag = "d" + d + "-tank" + i;
                jobs.add(new PumpJob("exchange-" + tag, base + SLOT_0600, base + SLOT_1800 - 1, exchangeSlots));
                jobs.add(new PumpJob("backflush-" + tag, base + SLOT_0600, base + SLOT_1200 - 1, 1));
                jobs.add(new PumpJob("solids-" + tag, base + SLOT_0600, base + SLOT_1800 - 1, 1));
            }
        }
        if (panelCleaning) {
            int lastDay = Math.min(days, PANEL_CLEANING_WINDOW_DAYS) - 1;
            int end = lastDay * Farm.SLOTS_PER_DAY + SLOT_1800 - 1;
            jobs.add(new PumpJob("panel-cleaning", SLOT_0600, end, 2));
        }
        return List.copyOf(jobs);
    }

    /** Pumps the WASTED solar can run per slot, after the aerators of {@code aerators}. */
    public static int[] freeCapacity(FarmDayModel model, FarmSchedule aerators, double pumpKw,
            double initialBatteryKwh, double oneWayEfficiency) {
        int[] cap = new int[model.slots()];
        double pumpKwhPerSlot = pumpKw * model.slotHours();
        double battery = initialBatteryKwh;
        for (int t = 0; t < model.slots(); t++) {
            int running = 0;
            for (int i = 0; i < model.tanks(); i++) {
                running += aerators.on(i, t) ? 1 : 0;
            }
            double before = battery;
            battery = model.energyStep(t, battery, running).nextBatteryKwh();
            double surplus = model.solarKwh(t) - running * model.aeratorKwhPerSlot();
            if (surplus > 0) {
                double absorbed = (battery - before) / oneWayEfficiency;
                double wasted = Math.max(0, surplus - absorbed);
                cap[t] = (int) Math.floor(wasted / pumpKwhPerSlot + 1e-9);
            }
        }
        return cap;
    }

    /**
     * A farm of {@code tanks} tanks planned over {@code days} days from
     * {@code start}: real jobs plus the wasted-solar capacity left by a simple
     * threshold aerator plan. Battery carries over from day to day.
     */
    public static SyntheticPumpJobs.Instance scaledFarm(WeatherYear weather, int tanks,
            LocalDate start, int days, boolean panelCleaning) {
        ModelParams p = ModelParams.defaults().scaledTo(tanks);
        Farm farm = new Farm(p, weather);
        int[] cap = new int[days * Farm.SLOTS_PER_DAY];
        double battery = p.reserveKwh();
        for (int d = 0; d < days; d++) {
            DiscretizedFarmDayModel model = DiscretizedFarmDayModel.standard(
                    farm, start.plusDays(d), 6.5, battery);
            FarmSchedule plan = new PerTankFarmScheduler(new ThresholdScheduler(0.5)).plan(model);
            int[] day = freeCapacity(model, plan, p.exchangePumpKw(), battery, p.batteryOneWay());
            System.arraycopy(day, 0, cap, d * Farm.SLOTS_PER_DAY, day.length);
            battery = endBattery(model, plan, battery);
        }
        return new SyntheticPumpJobs.Instance(jobs(p, days, panelCleaning), cap);
    }

    private static double endBattery(FarmDayModel model, FarmSchedule plan, double battery) {
        double b = battery;
        for (int t = 0; t < model.slots(); t++) {
            int running = 0;
            for (int i = 0; i < model.tanks(); i++) {
                running += plan.on(i, t) ? 1 : 0;
            }
            b = model.energyStep(t, b, running).nextBatteryKwh();
        }
        return b;
    }

    /** Total free pump-slots, for quick summaries. */
    public static int totalCapacity(int[] cap) {
        return Arrays.stream(cap).sum();
    }
}
