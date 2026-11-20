package fishpond.sim;

import fishpond.f1.FarmDayModel;
import fishpond.f1.FarmSchedule;
import fishpond.f2.PumpJob;
import java.util.ArrayList;
import java.util.List;

/**
 * Real-farm input for F2: which pump jobs exist today and how many pumps the
 * solar surplus left after F1 can run for free in each slot.
 *
 * <p>Jobs (per tank): daily water exchange, FAO 5-10 % of volume, here 7.5 %,
 * pumped at {@link #EXCHANGE_FLOW_M3_PER_H} [ASSUMED], within daylight hours.
 * Biofilter circulation is NOT a deferrable job: nitrifying bacteria need
 * continuous flow, so it stays a constant load (see docs/PARAMETERS.md).
 */
public final class PumpWorkload {

    public static final double EXCHANGE_FRACTION = 0.075;
    public static final double EXCHANGE_FLOW_M3_PER_H = 2.0;
    public static final int DAY_START_SLOT = 24;  // 06:00
    public static final int DAY_END_SLOT = 71;    // last slot starting before 18:00

    private PumpWorkload() {
    }

    public static List<PumpJob> dailyJobs(ModelParams p) {
        double hours = p.tankVolumeM3() * EXCHANGE_FRACTION / EXCHANGE_FLOW_M3_PER_H;
        int slots = (int) Math.ceil(hours / Farm.SLOT_HOURS);
        List<PumpJob> jobs = new ArrayList<>();
        for (int i = 0; i < p.tankCount(); i++) {
            jobs.add(new PumpJob("exchange-tank" + i, DAY_START_SLOT, DAY_END_SLOT, slots));
        }
        return jobs;
    }

    /** Pumps the solar surplus can run per slot after the F1 aerators. */
    public static int[] freeCapacity(FarmDayModel model, FarmSchedule aerators, double pumpKw) {
        int[] cap = new int[model.slots()];
        double pumpKwhPerSlot = pumpKw * model.slotHours();
        for (int t = 0; t < model.slots(); t++) {
            int running = 0;
            for (int i = 0; i < model.tanks(); i++) {
                running += aerators.on(i, t) ? 1 : 0;
            }
            double surplus = model.solarKwh(t) - running * model.aeratorKwhPerSlot();
            cap[t] = surplus <= 0 ? 0 : (int) Math.floor(surplus / pumpKwhPerSlot);
        }
        return cap;
    }
}
