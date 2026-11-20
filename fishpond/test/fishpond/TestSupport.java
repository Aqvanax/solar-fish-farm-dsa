package fishpond;

import java.util.function.Supplier;
import org.junit.jupiter.api.Assumptions;

/** Helpers shared by tests. */
public final class TestSupport {

    private TestSupport() {
    }

    /**
     * Runs code that calls a student's class. While the class still throws
     * {@code UnsupportedOperationException("TODO(student) ...")}, the test is
     * reported as SKIPPED instead of failed.
     */
    public static <T> T implemented(Supplier<T> call) {
        try {
            return call.get();
        } catch (UnsupportedOperationException e) {
            String msg = String.valueOf(e.getMessage());
            if (msg.startsWith("TODO(student)")) {
                Assumptions.abort("not written yet: " + msg);
            }
            throw e;
        }
    }

    public static void implemented(Runnable call) {
        implemented(() -> {
            call.run();
            return null;
        });
    }
}
