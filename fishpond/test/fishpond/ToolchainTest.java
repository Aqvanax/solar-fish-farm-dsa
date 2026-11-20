package fishpond;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Proves javac + JUnit run on this machine. Delete once real tests exist. */
class ToolchainTest {

    @Test
    void junitRuns() {
        assertTrue(Runtime.version().feature() >= 21, "needs JDK 21+");
    }
}
