package fishpond.f3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fishpond.f1.SingleTankDijkstra;
import fishpond.f1.TankSchedule;
import fishpond.sim.DiscretizedTankDayModel;
import fishpond.sim.Farm;
import fishpond.sim.SensorStream;
import fishpond.sim.TankDay;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Tier 3 on sensor streams with injected faults (brief: evaluation with a known answer). */
class Tier3Test {

    private static final LocalDate SUNNY = LocalDate.of(2024, 4, 8);
    private static final LocalDate RAINY = LocalDate.of(2024, 12, 10);
    private static Farm farm;

    @BeforeAll
    static void load() throws IOException {
        farm = Farm.loadDefault();
    }

    private record Run(List<Alert> alerts, int truthBelowAt, TankSchedule plan) {
    }

    private static Run run(LocalDate date, SensorStream.Faults faults, long seed) {
        TankDay day = farm.tankDay(date, 1);
        DiscretizedTankDayModel m = DiscretizedTankDayModel.standard(farm, day, 6.5, 2.0);
        TankSchedule plan = new SingleTankDijkstra().plan(m);
        SensorStream.Trace tr = SensorStream.generate(farm, day, plan, 6.5, faults, 0.03, seed);
        TankMonitor monitor = new TankMonitor(1, m, TankMonitor.Settings.defaults());
        List<Alert> alerts = new ArrayList<>();
        int below = -1;
        for (int min = 0; min < SensorStream.MINUTES_PER_DAY; min++) {
            monitor.update(min, tr.reading()[min], tr.expected()[min], tr.aeratorPowerKw()[min],
                    plan.on(min / 15)).ifPresent(alerts::add);
            if (below < 0 && tr.truth()[min] < m.oxygenThresholdMgL()) {
                below = min;
            }
        }
        return new Run(alerts, below, plan);
    }

    private static List<Alert> tier3(Run r) {
        return r.alerts().stream().filter(a -> a.tier() == 3).toList();
    }

    @Test
    void noFalseTier3AlarmWithoutFaultsEvenWithSpikesAndDropouts() {
        for (LocalDate date : new LocalDate[] {SUNNY, RAINY}) {
            for (long seed = 1; seed <= 3; seed++) {
                assertTrue(tier3(run(date, SensorStream.Faults.none(), seed)).isEmpty(), date + " seed " + seed);
                assertTrue(tier3(run(date, new SensorStream.Faults(-1, -1, 0, 45, 0.02), seed)).isEmpty(),
                        "spikes/dropouts, " + date + " seed " + seed);
            }
        }
    }

    @Test
    void brokenAeratorAtMidnightIsCaughtFastAndNamed() {
        for (LocalDate date : new LocalDate[] {SUNNY, RAINY}) {
            Run r = run(date, new SensorStream.Faults(0, -1, 0, 0, 0), 1);
            List<Alert> t3 = tier3(r);
            assertEquals(1, t3.size(), date.toString());
            assertEquals(Alert.Kind.AERATOR_FAILED, t3.get(0).kind());
            // A failure is only visible once the plan switches the aerator on (no power drawn).
            int firstOn = 0;
            while (!r.plan().on(firstOn)) {
                firstOn++;
            }
            assertTrue(t3.get(0).minute() <= firstOn * 15 + 30, date + " caught at minute " + t3.get(0).minute()
                    + ", plan first runs the aerator at minute " + firstOn * 15);
        }
        // Rainy night: oxygen starts well above the line, so tier 3 warns before it is crossed.
        Run rainy = run(RAINY, new SensorStream.Faults(0, -1, 0, 0, 0), 1);
        int lead = rainy.truthBelowAt() - tier3(rainy).get(0).minute();
        assertTrue(lead > 0, "lead time " + lead + " min");
        assertTrue(tier3(rainy).get(0).rescueMinutes() > 0);
    }

    @Test
    void slowSensorDriftIsToldApartFromAFailure() {
        for (LocalDate date : new LocalDate[] {SUNNY, RAINY}) {
            List<Alert> t3 = tier3(run(date, new SensorStream.Faults(-1, 300, 0.5, 0, 0), 1));
            assertEquals(1, t3.size(), date.toString());
            assertEquals(Alert.Kind.SENSOR_DRIFT, t3.get(0).kind());
            assertTrue(!t3.get(0).urgent());
        }
    }

    @Test
    void fastDropWithTheAeratorRunningIsUrgentNotSensorDrift() {
        // Readings falling at 2 to 6 mg/L per hour while the aerator draws normal power.
        for (LocalDate date : new LocalDate[] {SUNNY, RAINY}) {
            for (double perHour : new double[] {2, 3, 6}) {
                List<Alert> t3 = tier3(run(date, new SensorStream.Faults(-1, 300, perHour, 0, 0), 1));
                assertTrue(!t3.isEmpty(), date + " drop " + perHour);
                assertEquals(Alert.Kind.FAST_DROP_UNKNOWN, t3.get(0).kind(), date + " drop " + perHour);
                assertTrue(t3.get(0).urgent());
            }
        }
    }

    @Test
    void lowOxygenIsStillReportedWhenOnlyADriftAlertIsOpen() {
        // "Check the sensor" must not hide a median that later reaches the threshold.
        List<Alert> alerts = run(RAINY, new SensorStream.Faults(-1, 300, 0.5, 0, 0), 1).alerts();
        assertEquals(Alert.Kind.SENSOR_DRIFT, alerts.get(0).kind());
        assertTrue(alerts.stream().anyMatch(a -> a.kind() == Alert.Kind.LOW_OXYGEN), alerts.toString());
    }

    @Test
    void boardPutsUrgentShortestRescueFirst() {
        AlertBoard board = new AlertBoard();
        board.raise(new Alert(0, 10, 3, Alert.Kind.SENSOR_DRIFT, 5));
        board.raise(new Alert(1, 20, 3, Alert.Kind.AERATOR_FAILED, 90));
        board.raise(new Alert(2, 30, 1, Alert.Kind.LOW_OXYGEN, 0));
        board.raise(new Alert(3, 5, 3, Alert.Kind.FAST_DROP_UNKNOWN, 90));
        List<Integer> tanks = board.sorted().stream().map(Alert::tank).toList();
        assertEquals(List.of(2, 3, 1, 0), tanks);
        assertEquals(2, board.next().tank());
        assertEquals(4, board.size());
    }
}
