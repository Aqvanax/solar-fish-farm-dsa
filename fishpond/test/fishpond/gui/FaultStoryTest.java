package fishpond.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fishpond.sim.SensorStream.Faults;
import org.junit.jupiter.api.Test;

/** The line above the F3 chart must agree with the plan that is drawn. */
class FaultStoryTest {

    private static boolean[] onAt(int... slots) {
        boolean[] on = new boolean[96];
        for (int s : slots) {
            on[s] = true;
        }
        return on;
    }

    @Test
    void failureWhileOffNamesTheFirstPlannedStart() {
        boolean[] plan = onAt(6);
        Faults f = new Faults(0, -1, 0, 0, 0);
        assertEquals(90, FaultStory.firstNeededMinute(f, plan));
        String text = FaultStory.describe(f, 1, plan);
        assertTrue(text.contains("Tank 2's aerator breaks at 00:00") && text.contains("OFF until 01:30"), text);
    }

    @Test
    void failureWhileOnShowsFromTheFaultItself() {
        Faults f = new Faults(605, -1, 0, 0, 0);
        assertEquals(605, FaultStory.firstNeededMinute(f, onAt(40)));
        assertTrue(FaultStory.describe(f, 0, onAt(40)).contains("ON at that time"));
    }

    @Test
    void failureAfterTheLastPlannedSlotIsNeverNeeded() {
        Faults f = new Faults(600, -1, 0, 0, 0);
        assertEquals(-1, FaultStory.firstNeededMinute(f, onAt(6)));
        assertTrue(FaultStory.describe(f, 0, onAt(6)).contains("rest of the day"));
    }

    @Test
    void otherScenariosSayTheAeratorsWork() {
        assertEquals(-1, FaultStory.firstNeededMinute(Faults.none(), onAt(6)));
        assertTrue(FaultStory.describe(Faults.none(), 0, onAt(6)).contains("Nothing is broken"));
        assertTrue(FaultStory.describe(new Faults(-1, 300, 0.5, 0, 0), 2, onAt(6)).contains("from 05:00"));
        assertTrue(FaultStory.describe(new Faults(-1, -1, 0, 45, 0.02), 2, onAt(6)).contains("every 45 minutes"));
    }
}
