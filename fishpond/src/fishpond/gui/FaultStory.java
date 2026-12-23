package fishpond.gui;

import fishpond.sim.SensorStream;

/** Says in words what the chosen fault is and when the plan first needs the broken aerator. */
final class FaultStory {

    private static final int MINUTES_PER_SLOT = 15;

    private FaultStory() {
    }

    /** First minute from the failure on at which the plan wants this aerator ON; -1 if none. */
    static int firstNeededMinute(SensorStream.Faults f, boolean[] planOn) {
        int fails = f.aeratorFailsAtMinute();
        if (fails < 0) {
            return -1;
        }
        for (int slot = fails / MINUTES_PER_SLOT; slot < planOn.length; slot++) {
            if (planOn[slot]) {
                return Math.max(fails, slot * MINUTES_PER_SLOT);
            }
        }
        return -1;
    }

    static String describe(SensorStream.Faults f, int tank, boolean[] planOn) {
        String name = "Tank " + (tank + 1);
        if (f.aeratorFailsAtMinute() >= 0) {
            String fact = name + "'s aerator breaks at " + clock(f.aeratorFailsAtMinute());
            int needed = firstNeededMinute(f, planOn);
            if (needed < 0) {
                return fact + ", but the plan keeps it OFF for the rest of the day.";
            }
            if (needed == f.aeratorFailsAtMinute()) {
                return fact + ". The plan has it ON at that time.";
            }
            return fact + ", but the plan keeps it OFF until " + clock(needed)
                    + ". Before that, a broken aerator looks the same as a good one.";
        }
        if (f.driftStartsAtMinute() >= 0) {
            return String.format("%s's sensor drifts by %.1f mg/L per hour from %s. All aerators work.",
                    name, f.driftMgLPerHour(), clock(f.driftStartsAtMinute()));
        }
        if (f.spikeEveryMinutes() > 0) {
            return String.format("%s's sensor sends a wrong value every %d minutes, and %.0f%% of its readings are "
                    + "missing. All aerators work.", name, f.spikeEveryMinutes(), 100 * f.dropoutProbability());
        }
        return "Nothing is broken, so any alarm is a false alarm.";
    }

    static String clock(int minute) {
        return String.format("%02d:%02d", minute / 60, minute % 60);
    }
}
