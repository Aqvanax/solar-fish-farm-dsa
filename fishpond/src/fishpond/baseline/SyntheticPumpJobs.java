package fishpond.baseline;

import fishpond.f2.PumpJob;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Random F2 instances for scaling experiments (the real farm has only a few
 * jobs). {@code windowSlots} controls how much the job windows overlap.
 */
public final class SyntheticPumpJobs {

    public record Instance(List<PumpJob> jobs, int[] freeCapacity) {
    }

    private SyntheticPumpJobs() {
    }

    public static Instance generate(int jobs, int slots, int windowSlots, int maxCapacity, long seed) {
        if (windowSlots < 1 || windowSlots > slots) {
            throw new IllegalArgumentException("window must be 1.." + slots);
        }
        Random rnd = new Random(seed);
        List<PumpJob> list = new ArrayList<>();
        for (int j = 0; j < jobs; j++) {
            int len = 1 + rnd.nextInt(windowSlots);
            int earliest = rnd.nextInt(slots - len + 1);
            int need = 1 + rnd.nextInt(len);
            list.add(new PumpJob("job" + j, earliest, earliest + len - 1, need));
        }
        int[] cap = new int[slots];
        for (int t = 0; t < slots; t++) {
            cap[t] = rnd.nextInt(maxCapacity + 1);
        }
        return new Instance(List.copyOf(list), cap);
    }
}
