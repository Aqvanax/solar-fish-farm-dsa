package fishpond.baseline;

import fishpond.f2.MaxFlow;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Baseline: Ford–Fulkerson with depth-first augmenting paths, the search the
 * course teaches first. Same residual graph as {@code EdmondsKarp}; only the
 * path search differs. Without the BFS shortest-path rule the number of
 * augmentations is bounded only by the flow value, O(E·|f|) in total.
 */
public final class FordFulkersonDfs implements MaxFlow {

    private final int vertexCount;
    private final List<List<Integer>> outgoing = new ArrayList<>();
    private final List<Integer> head = new ArrayList<>();
    private final List<Integer> residual = new ArrayList<>();
    private final List<Integer> capacity = new ArrayList<>();
    /** The pair the residual graph already carries a flow for, and that flow; -1 before the first call. */
    private int solvedSource = -1;
    private int solvedSink = -1;
    private long solvedFlow;
    private int augmentations;

    public FordFulkersonDfs(int vertexCount) {
        if (vertexCount < 2) {
            throw new IllegalArgumentException("need at least 2 vertices, got " + vertexCount);
        }
        this.vertexCount = vertexCount;
        for (int v = 0; v < vertexCount; v++) {
            outgoing.add(new ArrayList<>());
        }
    }

    @Override
    public int addEdge(int from, int to, int capacity) {
        checkVertex(from);
        checkVertex(to);
        if (capacity < 0) {
            throw new IllegalArgumentException("capacity must be >= 0, got " + capacity);
        }
        int id = this.capacity.size();
        this.capacity.add(capacity);
        addResidual(from, to, capacity);
        addResidual(to, from, 0);
        return id;
    }

    @Override
    public long maxFlow(int source, int sink) {
        checkVertex(source);
        checkVertex(sink);
        if (source == sink) {
            throw new IllegalArgumentException("source and sink must differ");
        }
        // A second call keeps augmenting the flow already in the residual graph (it finds
        // nothing new unless edges were added), so it still returns the whole max flow.
        if (solvedSource >= 0 && (solvedSource != source || solvedSink != sink)) {
            throw new IllegalStateException("network already carries a flow from " + solvedSource + " to "
                    + solvedSink + "; build a new one for " + source + " -> " + sink);
        }
        solvedSource = source;
        solvedSink = sink;
        long total = solvedFlow;
        int[] via = new int[vertexCount];
        while (findPath(source, sink, via)) {
            int bottleneck = Integer.MAX_VALUE;
            for (int v = sink; v != source; v = head.get(via[v] ^ 1)) {
                bottleneck = Math.min(bottleneck, residual.get(via[v]));
            }
            for (int v = sink; v != source; v = head.get(via[v] ^ 1)) {
                int e = via[v];
                residual.set(e, residual.get(e) - bottleneck);
                residual.set(e ^ 1, residual.get(e ^ 1) + bottleneck);
            }
            total += bottleneck;
            augmentations++;
        }
        solvedFlow = total;
        return total;
    }

    /** Augmenting paths used so far. */
    public int augmentations() {
        return augmentations;
    }

    @Override
    public int flowOn(int edgeId) {
        if (edgeId < 0 || edgeId >= capacity.size()) {
            throw new IllegalArgumentException("no edge " + edgeId);
        }
        return capacity.get(edgeId) - residual.get(2 * edgeId);
    }

    /** DFS over edges with residual capacity left; via[v] = edge used to enter v. */
    private boolean findPath(int source, int sink, int[] via) {
        Arrays.fill(via, -1);
        return dfs(source, sink, via, new boolean[vertexCount]);
    }

    /** Goes as deep as it can along the first usable edge, backing up only at a dead end. */
    private boolean dfs(int u, int sink, int[] via, boolean[] seen) {
        if (u == sink) {
            return true;
        }
        seen[u] = true;
        for (int e : outgoing.get(u)) {
            int v = head.get(e);
            if (!seen[v] && residual.get(e) > 0) {
                via[v] = e;
                if (dfs(v, sink, via, seen)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void addResidual(int from, int to, int cap) {
        outgoing.get(from).add(head.size());
        head.add(to);
        residual.add(cap);
    }

    private void checkVertex(int v) {
        if (v < 0 || v >= vertexCount) {
            throw new IllegalArgumentException("vertex " + v + " not in 0.." + (vertexCount - 1));
        }
    }
}
