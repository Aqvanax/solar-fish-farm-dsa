package fishpond.sim;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fishpond.f1.UrgencyGreedy;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Closed-loop planning: re-plan every slot from the measured oxygen and battery. */
class RollingHorizonTest {

    private static Farm farm;

    @BeforeAll
    static void load() throws IOException {
        farm = Farm.loadDefault();
    }

    @Test
    void persistenceForecastIsYesterdaysWeather() {
        Farm forecast = farm.persistenceForecast();
        TankDay predicted = forecast.tankDay(LocalDate.of(2024, 4, 9), 0);
        TankDay yesterday = farm.tankDay(LocalDate.of(2024, 4, 8), 0);
        assertArrayEquals(yesterday.solarKwh(), predicted.solarKwh(), 1e-12);
        assertArrayEquals(yesterday.airTempC(), predicted.airTempC(), 1e-12);
    }

    /** With a perfect forecast every one-slot step is the discrete model's, so rounding down keeps it safe. */
    @Test
    void perfectForecastNeverDips() {
        FarmEvaluator evaluator = new FarmEvaluator(farm);
        double[] oxygen = new double[farm.params().tankCount()];
        Arrays.fill(oxygen, 6.5);
        for (int month = 1; month <= 12; month++) {
            DiscretizedFarmDayModel day = DiscretizedFarmDayModel.standard(farm, LocalDate.of(2024, month, 15), 6.5,
                    6.0);
            FarmDayResult r = evaluator.evaluate(day, new RollingHorizon(day, new UrgencyGreedy()), oxygen, 6.0);
            assertEquals(0, r.totalMinutesBelow(), 1e-9, "month " + month);
        }
    }

    @Test
    void reactsToMeasuredOxygen() {
        DiscretizedFarmDayModel day = DiscretizedFarmDayModel.standard(farm, LocalDate.of(2024, 4, 15), 6.5, 6.0);
        RollingHorizon controller = new RollingHorizon(day, new UrgencyGreedy());
        boolean[] calm = controller.decide(0, new double[] {8.5, 8.5, 8.5, 8.5}, 6.0);
        boolean[] gasping = controller.decide(0, new double[] {8.5, 5.0, 8.5, 8.5}, 6.0);
        assertTrue(gasping[1], "a tank at the threshold must run");
        assertEquals(4, calm.length);
    }
}
