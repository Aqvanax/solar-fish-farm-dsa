package fishpond.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fishpond.f1.UrgencyGreedy;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The discrete model must never be more optimistic than the tank: a level is
 * at most the true oxygen. With a monotone slot equation this holds slot after
 * slot by induction, so a plan that stays above the threshold on the levels
 * stays above it in the continuous simulation.
 */
class DiscretizationSafetyTest {

    private static final double EPS = 1e-9;
    private static Farm farm;

    @BeforeAll
    static void load() throws IOException {
        farm = Farm.loadDefault();
    }

    private static LocalDate fifteenth(int month) {
        return LocalDate.of(2024, month, 15);
    }

    @Test
    void nextLevelNeverAboveTrueOxygen() {
        for (int month = 1; month <= 12; month++) {
            for (int tank = 0; tank < farm.params().tankCount(); tank++) {
                TankDay day = farm.tankDay(fifteenth(month), tank);
                DiscretizedTankDayModel m = DiscretizedTankDayModel.standard(farm, day, 6.5, 2.0);
                for (int t = 0; t < m.slots(); t++) {
                    for (int d = 0; d < m.oxygenLevels(); d++) {
                        for (boolean on : new boolean[] {false, true}) {
                            double truth = SlotIntegrator.oxygenAfterSlot(farm.physics(), day, t, m.oxygenMgL(d), on);
                            double level = m.oxygenMgL(m.nextOxygenLevel(t, d, on));
                            assertTrue(level <= truth + EPS, month + "/" + tank + " slot " + t + " level " + d);
                        }
                    }
                }
            }
        }
    }

    @Test
    void slotEquationIsMonotoneInStartingOxygen() {
        for (int month = 1; month <= 12; month += 3) {
            TankDay day = farm.tankDay(fifteenth(month), 0);
            for (int t = 0; t < day.slots(); t++) {
                for (boolean on : new boolean[] {false, true}) {
                    double prev = Double.NEGATIVE_INFINITY;
                    for (int k = 0; k <= 90; k++) {
                        double next = SlotIntegrator.oxygenAfterSlot(farm.physics(), day, t, k * 0.1, on);
                        assertTrue(next >= prev - EPS, "month " + month + " slot " + t + " start " + k * 0.1);
                        prev = next;
                    }
                }
            }
        }
    }

    @Test
    void initialLevelNeverAboveStart() {
        TankDay day = farm.tankDay(fifteenth(4), 0);
        for (double start : new double[] {5.0, 5.1, 6.37, 6.5, 8.99}) {
            DiscretizedTankDayModel m = DiscretizedTankDayModel.standard(farm, day, start, 2.0);
            assertTrue(m.oxygenMgL(m.initialOxygenLevel()) <= start + EPS, "start " + start);
        }
    }

    @Test
    void greedyWithoutMarginStaysAboveThresholdInContinuousSimulation() {
        FarmEvaluator evaluator = new FarmEvaluator(farm);
        double[] oxygen = new double[farm.params().tankCount()];
        Arrays.fill(oxygen, 6.5);
        for (int month = 1; month <= 12; month++) {
            DiscretizedFarmDayModel model = DiscretizedFarmDayModel.standard(farm, fifteenth(month), 6.5, 6.0);
            FarmDayResult r = evaluator.evaluate(model, new UrgencyGreedy().plan(model), oxygen, 6.0);
            assertEquals(0, r.totalMinutesBelow(), 1e-9, "month " + month);
        }
    }
}
