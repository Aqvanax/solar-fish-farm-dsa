package fishpond.f1;

import static fishpond.TestSupport.implemented;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fishpond.baseline.AlwaysOnScheduler;
import fishpond.baseline.BruteForceSingleTank;
import fishpond.baseline.ThresholdScheduler;
import fishpond.sim.DiscreteScore;
import fishpond.sim.DiscreteScorer;
import fishpond.sim.DiscretizedTankDayModel;
import fishpond.sim.Farm;
import fishpond.sim.ModelParams;
import fishpond.sim.TankDay;
import fishpond.sim.TruncatedTankDayModel;
import fishpond.sim.WeatherYear;
import java.io.IOException;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Checks the student's {@link SingleTankDp} against brute force on small
 * windows and against the baselines on full days. SKIPPED until written.
 */
class SingleTankDpTest {

    private static final LocalDate SUNNY_MONDAY = LocalDate.of(2024, 4, 8);
    private static final LocalDate RAINY_DAY = LocalDate.of(2024, 12, 10);
    private static Farm farm;

    @BeforeAll
    static void load() throws IOException {
        farm = Farm.loadDefault();
    }

    private static DiscretizedTankDayModel day(Farm f, LocalDate date, int tank, double battery) {
        TankDay d = f.tankDay(date, tank);
        return DiscretizedTankDayModel.standard(f, d, 6.5, battery);
    }

    private static DiscreteScore dp(TankDayModel m) {
        TankSchedule s = implemented(() -> new SingleTankDp().plan(m));
        assertEquals(m.slots(), s.slots(), "schedule must cover every slot");
        return DiscreteScorer.score(m, s);
    }

    private static DiscreteScore brute(TankDayModel m) {
        return DiscreteScorer.score(m, new BruteForceSingleTank().plan(m));
    }

    @Test
    void matchesBruteForceAtNightWithBatteryAtReserve() {
        DiscretizedTankDayModel full = day(farm, SUNNY_MONDAY, 1, 0.0);
        for (int start : new int[] {0, 4, 76}) {
            TankDayModel m = new TruncatedTankDayModel(full, start, 16, 24, full.batteryReserveKwh());
            DiscreteScore mine = dp(m);
            DiscreteScore best = brute(m);
            assertEquals(best.slotsBelow(), mine.slotsBelow(), "slots below, window " + start);
            assertEquals(best.costVnd(), mine.costVnd(), 1e-6, "cost, window " + start);
        }
    }

    @Test
    void closeToBruteForceAroundSunsetWithBattery() {
        DiscretizedTankDayModel full = day(farm, SUNNY_MONDAY, 1, 0.0);
        TankDayModel m = new TruncatedTankDayModel(full, 66, 16, 22, 2.5);
        DiscreteScore mine = dp(m);
        DiscreteScore best = brute(m);
        assertEquals(best.slotsBelow(), mine.slotsBelow());
        // Rounding the battery to levels may cost a little; allow 5 %.
        assertTrue(mine.costVnd() <= best.costVnd() * 1.05 + 1.0,
                "DP cost " + mine.costVnd() + " vs optimum " + best.costVnd());
    }

    @Test
    void neverWorseThanBaselinesOnFullDays() {
        for (LocalDate date : new LocalDate[] {SUNNY_MONDAY, RAINY_DAY}) {
            for (int tank = 0; tank < farm.params().tankCount(); tank++) {
                DiscretizedTankDayModel m = day(farm, date, tank, 2.0);
                DiscreteScore mine = dp(m);
                for (SingleTankScheduler base : new SingleTankScheduler[] {
                        new AlwaysOnScheduler(), new ThresholdScheduler(0.5)}) {
                    DiscreteScore other = DiscreteScorer.score(m, base.plan(m));
                    assertTrue(mine.slotsBelow() <= other.slotsBelow(), date + " tank " + tank);
                    if (mine.slotsBelow() == other.slotsBelow()) {
                        assertTrue(mine.costVnd() <= other.costVnd() * 1.01 + 1.0,
                                date + " tank " + tank + ": " + mine + " vs " + other);
                    }
                }
            }
        }
    }

    @Test
    void infeasibleDayStillGetsTheBestPossiblePlan() throws IOException {
        // Threshold above saturation: every slot is below, so only cost matters.
        Farm strict = new Farm(ModelParams.defaults().withOxygenThreshold(8.8),
                WeatherYear.load(WeatherYear.DEFAULT_FILE));
        DiscretizedTankDayModel full = day(strict, SUNNY_MONDAY, 1, 0.0);
        TankDayModel m = new TruncatedTankDayModel(full, 0, 16, 26, full.batteryReserveKwh());
        DiscreteScore mine = dp(m);
        DiscreteScore best = brute(m);
        assertEquals(best.slotsBelow(), mine.slotsBelow());
        assertEquals(best.costVnd(), mine.costVnd(), 1e-6);
    }
}
