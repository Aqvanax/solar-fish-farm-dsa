package practice.dp;

/** Practice (CN 22/11): F(0)=0, F(1)=1, F(n)=F(n-1)+F(n-2). Two ways, both O(n). */
public final class Fibonacci {

    private Fibonacci() {
    }

    /** Top-down: recursion + memo array. */
    public static long memo(int n) {
        throw new UnsupportedOperationException("TODO(student): Fibonacci.memo");
    }

    /** Bottom-up: fill a table from 0 to n (or keep only the last two values). */
    public static long table(int n) {
        throw new UnsupportedOperationException("TODO(student): Fibonacci.table");
    }
}
