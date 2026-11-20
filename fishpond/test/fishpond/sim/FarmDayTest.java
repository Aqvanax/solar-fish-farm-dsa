package fishpond.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fishpond.f1.TankSchedule;
import java.io.IOException;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** End-to-end checks on real 2024 weather: the model behaves like a tank. */
class FarmDayTest {

    private static Farm farm;

    @BeforeAll
    static void load() throws IOException {
        farm = Farm.loadDefault();
    }

    /** Find the day of the cycle where a tank is heaviest within April 2024. */
    private static TankDay heavyAprilDay() {
        TankDay best = null;
        for (int d = 1; d <= 30; d++) {
            for (int tank = 0; tank < farm.params().tankCount(); tank++) {
                TankDay day = farm.tankDay(LocalDate.of(2024, 4, d), tank);
                if (best == null || day.biomassKg() > best.biomassKg()) {
                    best = day;
                }
            }
        }
        return best;
    }

    @Test
    void weatherFileIsComplete() throws IOException {
        WeatherYear w = WeatherYear.load(WeatherYear.DEFAULT_FILE);
        assertEquals(8784, w.hours());
        assertEquals(24.9, w.airTempAtHour(0), 1e-9);
    }

    @Test
    void solarIsZeroAtNightAndPositiveAtNoon() {
        TankDay day = farm.tankDay(LocalDate.of(2024, 4, 8), 0);
        assertEquals(0.0, day.solarKwh()[8], 1e-12);   // 02:00
        assertTrue(day.solarKwh()[48] > 0.1);          // 12:00
    }

    @Test
    void aeratorOffLetsOxygenFallBelowThreshold() {
        TankDay day = heavyAprilDay();
        boolean[] off = new boolean[day.slots()];
        TankDayResult r = new ScheduleEvaluator(farm).evaluate(day, new TankSchedule(off), 6.5, 2.0);
        assertTrue(r.minutesBelowThreshold() > 60, "no aeration should starve a heavy tank");
    }

    @Test
    void aeratorAlwaysOnKeepsHeavyTankAboveThreshold() {
        TankDay day = heavyAprilDay();
        TankDayResult r = new ScheduleEvaluator(farm)
                .evaluate(day, TankSchedule.alwaysOn(day.slots()), 6.5, 2.0);
        assertEquals(0.0, r.minutesBelowThreshold(), 1e-9, "aerator is undersized");
        assertTrue(r.gridKwh() > 0, "night aeration should need some grid energy");
    }

    @Test
    void discretisedTransitionsStayInRange() {
        TankDay day = farm.tankDay(LocalDate.of(2024, 12, 9), 2);
        DiscretizedTankDayModel m = DiscretizedTankDayModel.standard(farm, day, 6.5, 2.0);
        for (int t = 0; t < m.slots(); t++) {
            for (int d = 0; d < m.oxygenLevels(); d++) {
                int on = m.nextOxygenLevel(t, d, true);
                int off = m.nextOxygenLevel(t, d, false);
                assertTrue(on >= off, "aerating can never leave less oxygen");
                assertTrue(on >= 0 && on < m.oxygenLevels());
            }
        }
    }
}
