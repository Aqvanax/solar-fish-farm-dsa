package practice.dp;

/**
 * Practice (CN 22/11): number of paths from the top-left to the bottom-right
 * cell moving only right or down, never entering a blocked cell.
 */
public final class GridPaths {

    private GridPaths() {
    }

    /** {@code blocked[r][c]} is true for a wall. Returns 0 if start or end is blocked. */
    public static long count(boolean[][] blocked) {
        int rows = blocked.length;
        int cols = blocked[0].length;
        long[][] ways = new long[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (blocked[r][c]) {
                    ways[r][c] = 0;
                } else if (r == 0 && c == 0) {
                    ways[r][c] = 1;
                } else {
                    long fromAbove = r > 0 ? ways[r - 1][c] : 0;
                    long fromLeft = c > 0 ? ways[r][c - 1] : 0;
                    ways[r][c] = fromAbove + fromLeft;
                }
            }
        }
        return ways[rows - 1][cols - 1];
    }
}
