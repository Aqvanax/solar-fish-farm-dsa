package practice.graph;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;

/** Practice (T3 1/12): breadth-first search on an unweighted directed graph. */
public final class Bfs {

    private Bfs() {
    }

    /** Fewest edges from source to each vertex; -1 if unreachable. */
    public static int[] distances(List<List<Integer>> adjacency, int source) {
        int[] dist = new int[adjacency.size()];
        Arrays.fill(dist, -1);
        dist[source] = 0;
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        queue.add(source);
        while (!queue.isEmpty()) {
            int u = queue.poll();
            for (int v : adjacency.get(u)) {
                if (dist[v] < 0) {
                    dist[v] = dist[u] + 1;
                    queue.add(v);
                }
            }
        }
        return dist;
    }
}
