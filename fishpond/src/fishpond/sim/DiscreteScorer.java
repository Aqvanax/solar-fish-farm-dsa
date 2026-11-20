package fishpond.sim;

import fishpond.f1.EnergyStep;
import fishpond.f1.FarmDayModel;
import fishpond.f1.FarmSchedule;
import fishpond.f1.TankDayModel;
import fishpond.f1.TankSchedule;

/** Scores schedules on discretised models with the objective of SingleTankScheduler. */
public final class DiscreteScorer {

    private DiscreteScorer() {
    }

    public static DiscreteScore score(TankDayModel m, TankSchedule s) {
        if (s.slots() != m.slots()) {
            throw new IllegalArgumentException("schedule length " + s.slots() + " != " + m.slots());
        }
        int level = m.initialOxygenLevel();
        double battery = m.initialBatteryKwh();
        int below = 0;
        double cost = 0;
        double grid = 0;
        for (int t = 0; t < m.slots(); t++) {
            boolean on = s.on(t);
            level = m.nextOxygenLevel(t, level, on);
            if (m.belowThreshold(level)) {
                below++;
            }
            EnergyStep e = m.energyStep(t, battery, on);
            battery = e.nextBatteryKwh();
            cost += e.costVnd();
            grid += e.gridKwh();
        }
        return new DiscreteScore(below, cost, grid);
    }

    public static DiscreteScore score(FarmDayModel m, FarmSchedule s) {
        if (s.tanks() != m.tanks() || s.slots() != m.slots()) {
            throw new IllegalArgumentException("schedule shape does not match the farm model");
        }
        int[] level = new int[m.tanks()];
        for (int i = 0; i < m.tanks(); i++) {
            level[i] = m.initialOxygenLevel(i);
        }
        double battery = m.initialBatteryKwh();
        int below = 0;
        double cost = 0;
        double grid = 0;
        for (int t = 0; t < m.slots(); t++) {
            int running = 0;
            for (int i = 0; i < m.tanks(); i++) {
                boolean on = s.on(i, t);
                running += on ? 1 : 0;
                level[i] = m.nextOxygenLevel(i, t, level[i], on);
                if (m.belowThreshold(level[i])) {
                    below++;
                }
            }
            EnergyStep e = m.energyStep(t, battery, running);
            battery = e.nextBatteryKwh();
            cost += e.costVnd();
            grid += e.gridKwh();
        }
        return new DiscreteScore(below, cost, grid);
    }
}
