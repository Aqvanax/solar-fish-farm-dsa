package fishpond.baseline;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import fishpond.f1.SingleTankDijkstra;
import fishpond.f2.MaxFlowPumpScheduler;
import fishpond.f2.PumpAssignment;
import fishpond.sim.DiscreteScore;
import fishpond.sim.DiscreteScorer;
import fishpond.sim.DiscretizedTankDayModel;
import fishpond.sim.Farm;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** The alternatives used in the method-choice experiments give the same answers as the core. */
class MethodChoiceBaselinesTest {

    @Test
    void slotOrderDpFindsTheSameScoreAsDijkstra() throws IOException {
        Farm farm = Farm.loadDefault();
        for (LocalDate date : new LocalDate[] {LocalDate.of(2024, 4, 8), LocalDate.of(2024, 12, 10)}) {
            DiscretizedTankDayModel m = DiscretizedTankDayModel.standard(farm, farm.tankDay(date, 1), 6.5, 2.0);
            DiscreteScore dp = DiscreteScorer.score(m, new SingleTankDp(51).plan(m));
            DiscreteScore dijkstra = DiscreteScorer.score(m, new SingleTankDijkstra(51).plan(m));
            assertEquals(dp.slotsBelow(), dijkstra.slotsBelow(), date.toString());
            assertEquals(dp.costVnd(), dijkstra.costVnd(), 1.0, date.toString());
        }
    }

    @Test
    void depthFirstFordFulkersonFindsTheSameMaxFlow() {
        for (long seed = 1; seed <= 200; seed++) {
            SyntheticPumpJobs.Instance in = SyntheticPumpJobs.generate(8, 16, 5, 3, seed);
            PumpAssignment bfs = new MaxFlowPumpScheduler().schedule(in.jobs(), in.freeCapacity());
            PumpAssignment dfs = new MaxFlowPumpScheduler(FordFulkersonDfs::new)
                    .schedule(in.jobs(), in.freeCapacity());
            assertNull(AssignmentChecker.violation(in.jobs(), in.freeCapacity(), dfs), "seed " + seed);
            assertEquals(bfs.freeSlotsUsed(), dfs.freeSlotsUsed(), "seed " + seed);
        }
    }

    @Test
    void treeMedianMatchesSortedBaselineWithRepeatedValues() {
        Random rnd = new Random(5);
        for (int w : new int[] {1, 2, 5, 60}) {
            TreeMedian mine = new TreeMedian(w);
            SortedWindowMedian ref = new SortedWindowMedian(w);
            for (int i = 0; i < 2000; i++) {
                double x = rnd.nextInt(12) / 2.0;
                mine.add(x);
                ref.add(x);
                assertEquals(ref.median(), mine.median(), 1e-12, "w=" + w + " i=" + i);
                assertEquals(ref.size(), mine.size());
            }
        }
    }
}
