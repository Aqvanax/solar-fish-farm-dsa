package fishpond.bench;

import java.util.Arrays;
import java.util.function.Supplier;

/** Wall-clock timing with warm-up; reports p50 and p95 in milliseconds. */
final class Timer {

    record Result<T>(T value, double p50Ms, double p95Ms) {
    }

    private Timer() {
    }

    static <T> Result<T> time(int warmups, int runs, Supplier<T> task) {
        for (int i = 0; i < warmups; i++) {
            task.get();
        }
        double[] ms = new double[runs];
        T value = null;
        for (int i = 0; i < runs; i++) {
            long start = System.nanoTime();
            value = task.get();
            ms[i] = (System.nanoTime() - start) / 1e6;
        }
        Arrays.sort(ms);
        return new Result<>(value, percentile(ms, 0.50), percentile(ms, 0.95));
    }

    private static double percentile(double[] sorted, double q) {
        int i = (int) Math.ceil(q * sorted.length) - 1;
        return sorted[Math.max(0, Math.min(sorted.length - 1, i))];
    }
}
