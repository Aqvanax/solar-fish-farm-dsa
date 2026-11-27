package practice.dp;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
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
        return solve(n, edges, source, new int[n]);
    }

    /** Vertices of one shortest path source..target, or an empty list if unreachable. */
    public static List<Integer> path(int n, int[][] edges, int source, int target) {
        int[] via = new int[n];
        long[] dist = solve(n, edges, source, via);
        if (dist[target] == UNREACHABLE) {
            return List.of();
        }
        List<Integer> path = new ArrayList<>();
        for (int v = target; v != source; v = via[v]) {
            path.add(v);
        }
        path.add(source);
        Collections.reverse(path);
        return path;
    }

    /** Relax edges in order of their start vertex: every vertex is final before it is used. */
    private static long[] solve(int n, int[][] edges, int source, int[] via) {
        List<List<int[]>> out = new ArrayList<>();
        for (int v = 0; v < n; v++) {
            out.add(new ArrayList<>());
        }
        for (int[] e : edges) {
            out.get(e[0]).add(e);
        }
        long[] dist = new long[n];
        Arrays.fill(dist, UNREACHABLE);
        dist[source] = 0;
        for (int u = 0; u < n; u++) {
            if (dist[u] == UNREACHABLE) {
                continue;
            }
            for (int[] e : out.get(u)) {
                if (dist[u] + e[2] < dist[e[1]]) {
                    dist[e[1]] = dist[u] + e[2];
                    via[e[1]] = u;
                }
            }
        }
        return dist;
    }
}
