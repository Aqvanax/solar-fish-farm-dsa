package fishpond.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fishpond.f1.EnergyStep;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

/** Checks each sourced formula against the number its source states. */
class SimBasicsTest {

    private final ModelParams p = ModelParams.defaults();

    @Test
    void saturationMatchesUsgsTable() {
        assertEquals(9.09, OxygenSaturation.mgPerL(20), 0.02);
        assertEquals(8.26, OxygenSaturation.mgPerL(25), 0.02);
        assertEquals(7.56, OxygenSaturation.mgPerL(30), 0.02);
    }

    @Test
    void tariffBands() {
        LocalDate monday = LocalDate.of(2024, 4, 8);
        LocalDate sunday = LocalDate.of(2024, 4, 14);
        assertEquals(EvnTariff.OFF_PEAK, EvnTariff.priceAt(monday, LocalTime.of(5, 45)));
        assertEquals(EvnTariff.NORMAL, EvnTariff.priceAt(monday, LocalTime.of(6, 0)));
        assertEquals(EvnTariff.NORMAL, EvnTariff.priceAt(monday, LocalTime.of(17, 15)));
        assertEquals(EvnTariff.PEAK, EvnTariff.priceAt(monday, LocalTime.of(17, 30)));
        assertEquals(EvnTariff.PEAK, EvnTariff.priceAt(monday, LocalTime.of(22, 15)));
        assertEquals(EvnTariff.NORMAL, EvnTariff.priceAt(monday, LocalTime.of(22, 30)));
        assertEquals(EvnTariff.NORMAL, EvnTariff.priceAt(sunday, LocalTime.of(18, 0)));
    }

    @Test
    void respirationFitReproducesKorea99Points() {
        TankPhysics physics = new TankPhysics(p);
        assertEquals(319, physics.respirationPerKg(4, 20), 3);
        assertEquals(69, physics.respirationPerKg(400, 20), 1);
        double ratio = physics.respirationPerKg(400, 30) / physics.respirationPerKg(400, 20);
        assertEquals(1.79, ratio, 1e-9);
    }

    @Test
    void sdaDecaysToOne() {
        TankPhysics physics = new TankPhysics(p);
        assertEquals(p.sdaPeakFactor(), physics.sdaFactor(0), 1e-9);
        assertEquals(1.0, physics.sdaFactor(p.digestionHours()), 1e-9);
        assertEquals(1.0, physics.sdaFactor(Double.POSITIVE_INFINITY), 1e-9);
    }

    @Test
    void growthHitsStockingAndHarvestWeights() {
        FishGrowth g = new FishGrowth(p);
        assertEquals(20, g.weightG(0), 1e-9);
        assertEquals(450, g.weightG(p.cycleDays()), 1e-6);
        assertEquals(45, g.cycleDay(1, 0));
        assertEquals(g.dailyFeedKg(100) * 0.30 * 0.092, g.dailyTanKg(100), 1e-12);
    }

    @Test
    void energySurplusChargesUntilFull() {
        EnergyModel e = new EnergyModel(2.0, 0.5, 0.9);
        EnergyStep s = e.step(1.95, 1.0, 0.2, 2000);
        assertEquals(2.0, s.nextBatteryKwh(), 1e-12);
        assertEquals(0.0, s.gridKwh(), 1e-12);
    }

    @Test
    void energyDeficitUsesBatteryDownToReserveThenGrid() {
        EnergyModel e = new EnergyModel(2.0, 0.5, 0.9);
        EnergyStep s = e.step(0.6, 0.0, 0.5, 2000);
        double fromBattery = 0.1 * 0.9;
        assertEquals(0.5, s.nextBatteryKwh(), 1e-12);
        assertEquals(0.5 - fromBattery, s.gridKwh(), 1e-12);
        assertEquals((0.5 - fromBattery) * 2000, s.costVnd(), 1e-9);
    }
}
