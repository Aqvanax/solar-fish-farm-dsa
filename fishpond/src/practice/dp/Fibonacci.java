package practice.dp;

import java.util.Arrays;

/** Practice (CN 22/11): F(0)=0, F(1)=1, F(n)=F(n-1)+F(n-2). Two ways, both O(n). */
public final class Fibonacci {

    private Fibonacci() {
    }

    /** Top-down: recursion + memo array. */
    public static long memo(int n) {
        long[] memo = new long[n + 1];
        Arrays.fill(memo, -1);
        return memo(n, memo);
    }

    private static long memo(int n, long[] memo) {
        if (n < 2) {
            return n;
        }
        if (memo[n] < 0) {
            memo[n] = memo(n - 1, memo) + memo(n - 2, memo);
        }
        return memo[n];
    }

    /** Bottom-up: fill a table from 0 to n (or keep only the last two values). */
    public static long table(int n) {
        long previous = 0;
        long current = 1;
        if (n == 0) {
            return 0;
        }
        for (int i = 2; i <= n; i++) {
            long next = previous + current;
            previous = current;
            current = next;
        }
        return current;
    }
}
