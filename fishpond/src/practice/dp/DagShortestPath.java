package practice.dp;

import java.util.List;

/**
 * Practice (T3 24/11): shortest paths in a DAG whose vertices 0..n-1 are
 * already in topological order (every edge goes from a smaller to a larger
 * index). This is the exact shape of the F1 DP: slots only move forward.
 *
 * <p>{@code edges[k] = {from, to, weight}}, weights may be negative.
 */
public final class DagShortestPath {

    /** Marks an unreachable vertex in {@link #distances}. */
    public static final long UNREACHABLE = Long.MAX_VALUE;

    private DagShortestPath() {
    }

    public static long[] distances(int n, int[][] edges, int source) {
        throw new UnsupportedOperationException("TODO(student): DagShortestPath.distances");
    }

    /** Vertices of one shortest path source..target, or an empty list if unreachable. */
    public static List<Integer> path(int n, int[][] edges, int source, int target) {
        throw new UnsupportedOperationException("TODO(student): DagShortestPath.path");
    }
}
