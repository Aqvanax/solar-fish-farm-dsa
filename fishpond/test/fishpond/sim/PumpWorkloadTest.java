package fishpond.sim;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fishpond.baseline.AssignmentChecker;
import fishpond.baseline.FixedHoursScheduler;
import fishpond.baseline.SyntheticPumpJobs;
import fishpond.f1.UrgencyGreedy;
import fishpond.f2.PumpAssignment;
import java.io.IOException;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Real and scaled F2 instances built from the farm. */
class PumpWorkloadTest {

    private static WeatherYear weather;

    @BeforeAll
    static void load() throws IOException {
        weather = WeatherYear.load(WeatherYear.DEFAULT_FILE);
    }

    @Test
    void fourTanksOneDayHasThreeJobsPerTank() {
        SyntheticPumpJobs.Instance in = PumpWorkload.scaledFarm(weather, 4, LocalDate.of(2024, 4, 8), 1, false);
        assertEquals(12, in.jobs().size());
        assertEquals(96, in.freeCapacity().length);
        assertEquals(0, in.freeCapacity()[8], "no free solar at 02:00");
    }

    @Test
    void freeCapacityIsWhatTheF1GreedyPlanLeaves() {
        LocalDate day = LocalDate.of(2024, 4, 8);
        ModelParams p = ModelParams.defaults().scaledTo(4);
        DiscretizedFarmDayModel model = DiscretizedFarmDayModel.standard(
                new Farm(p, weather), day, 6.5, p.reserveKwh());
        int[] expected = PumpWorkload.freeCapacity(model, new UrgencyGreedy().plan(model),
                p.exchangePumpKw(), p.reserveKwh(), p.batteryOneWay());
        assertArrayEquals(expected, PumpWorkload.scaledFarm(weather, 4, day, 1, false).freeCapacity());
    }

    @Test
    void sunnyWeekHasMoreWastedSolarThanRainyWeek() {
        int sunny = PumpWorkload.totalCapacity(
                PumpWorkload.scaledFarm(weather, 4, LocalDate.of(2024, 4, 8), 7, true).freeCapacity());
        int rainy = PumpWorkload.totalCapacity(
                PumpWorkload.scaledFarm(weather, 4, LocalDate.of(2024, 12, 9), 7, true).freeCapacity());
        assertTrue(sunny > rainy, "sunny " + sunny + " vs rainy " + rainy);
    }

    @Test
    void scaledFarmIsAValidInstance() {
        SyntheticPumpJobs.Instance in = PumpWorkload.scaledFarm(weather, 20, LocalDate.of(2024, 7, 1), 7, true);
        assertEquals(20 * 3 * 7 + 1, in.jobs().size());
        PumpAssignment a = new FixedHoursScheduler().schedule(in.jobs(), in.freeCapacity());
        assertNull(AssignmentChecker.violation(in.jobs(), in.freeCapacity(), a));
    }
}
