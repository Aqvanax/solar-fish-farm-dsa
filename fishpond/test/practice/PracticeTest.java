package practice;

import static fishpond.TestSupport.implemented;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Random;
import org.junit.jupiter.api.Test;
import practice.dp.DagShortestPath;
import practice.dp.Fibonacci;
import practice.dp.GridPaths;
import practice.dp.Knapsack01;
import practice.graph.Bfs;
import practice.heap.MinHeap;

/** Self-check for the practice exercises. Unwritten ones show as SKIPPED. */
class PracticeTest {

    @Test
    void heapPollsInSortedOrderLikePriorityQueue() {
        implemented(() -> {
            Random rnd = new Random(7);
            MinHeap mine = new MinHeap();
            PriorityQueue<Integer> ref = new PriorityQueue<>();
            for (int i = 0; i < 2000; i++) {
                if (ref.isEmpty() || rnd.nextInt(3) > 0) {
                    int k = rnd.nextInt(100) - 50;
                    mine.insert(k);
                    ref.add(k);
                } else {
                    assertEquals(ref.peek(), mine.peek());
                    assertEquals(ref.poll(), mine.poll());
                }
                assertEquals(ref.size(), mine.size());
            }
        });
    }

    @Test
    void heapEmptyThrows() {
        implemented(() -> {
            MinHeap h = new MinHeap();
            assertTrue(h.isEmpty());
            assertThrows(IllegalStateException.class, h::poll);
        });
    }

    @Test
    void fibonacci() {
        implemented(() -> {
            long[] expected = {0, 1, 1, 2, 3, 5, 8, 13};
            for (int n = 0; n < expected.length; n++) {
                assertEquals(expected[n], Fibonacci.memo(n));
                assertEquals(expected[n], Fibonacci.table(n));
            }
            assertEquals(12586269025L, Fibonacci.table(50));
            assertEquals(12586269025L, Fibonacci.memo(50));
        });
    }

    @Test
    void gridPaths() {
        implemented(() -> {
            assertEquals(6, GridPaths.count(new boolean[3][3]));
            boolean[][] g = new boolean[3][3];
            g[1][1] = true;
            assertEquals(2, GridPaths.count(g));
            g[0][0] = true;
            assertEquals(0, GridPaths.count(g));
            assertEquals(35345263800L, GridPaths.count(new boolean[20][20]));
        });
    }

    @Test
    void knapsack() {
        implemented(() -> {
            int[] w = {3, 4, 2, 5};
            int[] v = {30, 50, 15, 60};
            assertEquals(80, Knapsack01.bestValue(w, v, 7));
            boolean[] pick = Knapsack01.chosen(w, v, 7);
            int weight = 0;
            int value = 0;
            for (int i = 0; i < w.length; i++) {
                if (pick[i]) {
                    weight += w[i];
                    value += v[i];
                }
            }
            assertTrue(weight <= 7);
            assertEquals(80, value);
            assertEquals(0, Knapsack01.bestValue(w, v, 1));
        });
    }

    @Test
    void dagShortestPath() {
        implemented(() -> {
            int[][] edges = {{0, 1, 1}, {0, 2, 4}, {1, 2, 2}, {1, 3, 7}, {2, 3, 1}, {3, 4, -3}};
            long[] d = DagShortestPath.distances(6, edges, 0);
            assertArrayEquals(new long[] {0, 1, 3, 4, 1, DagShortestPath.UNREACHABLE}, d);
            assertEquals(List.of(0, 1, 2, 3, 4), DagShortestPath.path(6, edges, 0, 4));
            assertEquals(List.of(), DagShortestPath.path(6, edges, 0, 5));
        });
    }

    @Test
    void bfs() {
        implemented(() -> {
            List<List<Integer>> adj = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                adj.add(new ArrayList<>());
            }
            adj.get(0).addAll(List.of(1, 2));
            adj.get(1).add(3);
            adj.get(2).addAll(List.of(3, 4));
            adj.get(3).add(4);
            assertArrayEquals(new int[] {0, 1, 1, 2, 2, -1}, Bfs.distances(adj, 0));
        });
    }
}
