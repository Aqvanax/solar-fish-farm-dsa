package practice.dp;

/**
 * Practice (CN 22/11 by hand, T2 23/11 in code): 0/1 knapsack.
 * Item i has weight w[i] and value v[i]; each item is taken at most once.
 */
public final class Knapsack01 {

    private Knapsack01() {
    }

    /** Largest total value with total weight &lt;= capacity. */
    public static int bestValue(int[] w, int[] v, int capacity) {
        return table(w, v, capacity)[w.length][capacity];
    }

    /** Which items an optimal answer takes (reconstruct from the table). */
    public static boolean[] chosen(int[] w, int[] v, int capacity) {
        int[][] best = table(w, v, capacity);
        boolean[] take = new boolean[w.length];
        int left = capacity;
        for (int i = w.length; i > 0; i--) {
            if (best[i][left] != best[i - 1][left]) {
                take[i - 1] = true;
                left -= w[i - 1];
            }
        }
        return take;
    }

    /** best[i][c] = best value using only the first i items with capacity c. */
    private static int[][] table(int[] w, int[] v, int capacity) {
        int[][] best = new int[w.length + 1][capacity + 1];
        for (int i = 1; i <= w.length; i++) {
            for (int c = 0; c <= capacity; c++) {
                best[i][c] = best[i - 1][c];
                if (w[i - 1] <= c) {
                    best[i][c] = Math.max(best[i][c], best[i - 1][c - w[i - 1]] + v[i - 1]);
                }
            }
        }
        return best;
    }
}
