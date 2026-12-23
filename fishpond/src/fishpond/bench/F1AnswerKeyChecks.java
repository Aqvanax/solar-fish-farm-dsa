package fishpond.bench;

import fishpond.baseline.BruteForceSingleTank;
import fishpond.f1.SingleTankDijkstra;
import fishpond.f1.TankDayModel;
import fishpond.sim.DiscreteScore;
import fishpond.sim.DiscreteScorer;
import fishpond.sim.DiscretizedTankDayModel;
import fishpond.sim.Farm;
import fishpond.sim.SlotIntegrator;
import fishpond.sim.TankDay;
import fishpond.sim.TruncatedTankDayModel;
import java.time.LocalDate;

/**
 * The two F1 checks quoted in Section 3.1 of the report: Dijkstra against brute
 * force on short windows, and the monotone slot equation behind rounding down.
 */
final class F1AnswerKeyChecks {

    private static final int WINDOW_SLOTS = 16;
    private static final int WINDOW_STEP = 8;
    private static final int DAY_OF_MONTH = 15;
    private static final double START_OXYGEN = 6.5;
    private static final double[] START_BATTERY_KWH = {0, 0.15, 0.3, 0.6, 1.0};
    private static final double MONEY_EPS = 1e-6;
    private static final double OXYGEN_EPS = 1e-9;
    private static final int OXYGEN_STARTS = 181;
    private static final double OXYGEN_STEP = 0.05;

    private final Farm farm;

    F1AnswerKeyChecks(Farm farm) {
        this.farm = farm;
    }

    /** Every window of 16 slots, all 65 536 plans, battery followed exactly by brute force. */
    Table shortWindows() {
        Table table = new Table("F1.11 Dijkstra vs brute force, 16-slot windows",
                "12 days (15th of each month), 4 tanks, windows starting every 8 slots.",
                "start_battery_kwh", "windows", "same_slots_below", "same_cost", "max_extra_vnd");
        for (double battery : START_BATTERY_KWH) {
            int windows = 0;
            int sameBelow = 0;
            int sameCost = 0;
            double maxExtra = 0;
            for (int month = 1; month <= 12; month++) {
                for (int tank = 0; tank < farm.params().tankCount(); tank++) {
                    DiscretizedTankDayModel day = DiscretizedTankDayModel.standard(farm,
                            day(month, tank), START_OXYGEN, battery);
                    for (int start = 0; start + WINDOW_SLOTS <= day.slots(); start += WINDOW_STEP) {
                        TankDayModel window = new TruncatedTankDayModel(day, start, WINDOW_SLOTS,
                                day.initialOxygenLevel(), battery);
                        DiscreteScore fast = DiscreteScorer.score(window, new SingleTankDijkstra().plan(window));
                        DiscreteScore key = DiscreteScorer.score(window, new BruteForceSingleTank().plan(window));
                        double extra = fast.costVnd() - key.costVnd();
                        windows++;
                        boolean below = fast.slotsBelow() == key.slotsBelow();
                        sameBelow += below ? 1 : 0;
                        sameCost += below && Math.abs(extra) < MONEY_EPS ? 1 : 0;
                        maxExtra = below ? Math.max(maxExtra, extra) : maxExtra;
                    }
                }
            }
            table.row(battery, windows, sameBelow, sameCost, maxExtra);
        }
        return table;
    }

    /** More oxygen at the start of a slot must never give less at the end. */
    Table monotoneSlotEquation() {
        Table table = new Table("F1.12 Monotone slot equation",
                "12 days, 4 tanks, every slot, aerator off and on, 181 starting levels from 0 to 9 mg/L.",
                "cases", "violations");
        long cases = 0;
        long violations = 0;
        for (int month = 1; month <= 12; month++) {
            for (int tank = 0; tank < farm.params().tankCount(); tank++) {
                TankDay day = day(month, tank);
                for (int t = 0; t < day.slots(); t++) {
                    for (boolean on : new boolean[] {false, true}) {
                        double previous = Double.NEGATIVE_INFINITY;
                        for (int k = 0; k < OXYGEN_STARTS; k++) {
                            double next = SlotIntegrator.oxygenAfterSlot(farm.physics(), day, t, k * OXYGEN_STEP, on);
                            cases++;
                            violations += next < previous - OXYGEN_EPS ? 1 : 0;
                            previous = next;
                        }
                    }
                }
            }
        }
        table.row(cases, violations);
        return table;
    }

    private TankDay day(int month, int tank) {
        return farm.tankDay(LocalDate.of(2024, month, DAY_OF_MONTH), tank);
    }
}
