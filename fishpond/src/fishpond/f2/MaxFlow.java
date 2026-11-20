package fishpond.f2;

/**
 * Maximum flow on a directed graph with vertices 0..n-1.
 *
 * <p>Contract type (Claude). Implementation: {@link EdmondsKarp} (student).
 */
public interface MaxFlow {

    /** Adds edge from -> to with the given capacity; returns its edge id. */
    int addEdge(int from, int to, int capacity);

    /** Computes the maximum flow from source to sink. */
    long maxFlow(int source, int sink);

    /** Flow on an edge after {@link #maxFlow} has run. */
    int flowOn(int edgeId);
}
