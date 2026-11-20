package fishpond.f1;

import static fishpond.TestSupport.implemented;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fishpond.baseline.AlwaysOnScheduler;
import fishpond.baseline.PerTankFarmScheduler;
import fishpond.baseline.ThresholdScheduler;
import fishpond.sim.DiscreteScore;
import fishpond.sim.DiscreteScorer;
import fishpond.sim.DiscretizedFarmDayModel;
import fishpond.sim.Farm;
import fishpond.sim.FarmDayResult;
import fishpond.sim.FarmEvaluator;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Multi-tank model, baselines, and the shape of the student's greedy. */
class FarmModelTest {

    private static final LocalDate DAY = LocalDate.of(2024, 4, 8);
    private static Farm farm;

    @BeforeAll
    static void load() throws IOException {
        farm = Farm.loadDefault();
    }

    @Test
    void sharedBatteryIsTheSumOfTankShares() {
        DiscretizedFarmDayModel m = DiscretizedFarmDayModel.standard(farm, DAY, 6.5, 6.0);
        assertEquals(farm.tankEnergyModel().capacityKwh() * m.tanks(), m.batteryCapacityKwh(), 1e-9);
        assertTrue(m.solarKwh(48) > m.aeratorKwhPerSlot() * m.tanks(), "noon sun runs all aerators");
    }

    @Test
    void thresholdBaselineSavesEnergyOverAlwaysOn() {
        DiscretizedFarmDayModel m = DiscretizedFarmDayModel.standard(farm, DAY, 6.5, 6.0);
        DiscreteScore always = DiscreteScorer.score(m,
                new PerTankFarmScheduler(new AlwaysOnScheduler()).plan(m));
        DiscreteScore threshold = DiscreteScorer.score(m,
                new PerTankFarmScheduler(new ThresholdScheduler(0.5)).plan(m));
        assertEquals(0, always.slotsBelow());
        assertTrue(threshold.gridKwh() < always.gridKwh());
    }

    @Test
    void continuousEvaluatorAgreesWithAlwaysOnBeingSafe() {
        DiscretizedFarmDayModel m = DiscretizedFarmDayModel.standard(farm, DAY, 6.5, 6.0);
        FarmSchedule s = new PerTankFarmScheduler(new AlwaysOnScheduler()).plan(m);
        double[] o = new double[m.tanks()];
        Arrays.fill(o, 6.5);
        FarmDayResult r = new FarmEvaluator(farm).evaluate(m, s, o, 6.0);
        assertEquals(0.0, r.totalMinutesBelow(), 1e-9);
    }

    @Test
    void greedyReturnsAFullSchedule() {
        DiscretizedFarmDayModel m = DiscretizedFarmDayModel.standard(farm, DAY, 6.5, 6.0);
        FarmSchedule s = implemented(() -> new UrgencyGreedy().plan(m));
        assertEquals(m.tanks(), s.tanks());
        assertEquals(m.slots(), s.slots());
    }
}
