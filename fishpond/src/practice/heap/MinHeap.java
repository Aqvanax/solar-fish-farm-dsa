package practice.heap;

/**
 * Practice (T7 21/11): a binary min-heap of ints stored in an array.
 * Write it yourself; do not wrap java.util.PriorityQueue.
 * Check with: ./test.sh (practice.heap.MinHeapTest).
 */
public final class MinHeap {

    public MinHeap() {
        // TODO(student)
    }

    public void insert(int key) {
        throw new UnsupportedOperationException("TODO(student): MinHeap.insert");
    }

    /** Smallest key without removing it. @throws IllegalStateException if empty */
    public int peek() {
        throw new UnsupportedOperationException("TODO(student): MinHeap.peek");
    }

    /** Removes and returns the smallest key. @throws IllegalStateException if empty */
    public int poll() {
        throw new UnsupportedOperationException("TODO(student): MinHeap.poll");
    }

    public int size() {
        throw new UnsupportedOperationException("TODO(student): MinHeap.size");
    }

    public boolean isEmpty() {
        return size() == 0;
    }
}
