package practice.heap;

import java.util.Arrays;

/**
 * Practice (T7 21/11): a binary min-heap of ints stored in an array.
 * Children of index i sit at 2i+1 and 2i+2, its parent at (i-1)/2; every
 * parent is &lt;= its children, so the minimum is at index 0.
 */
public final class MinHeap {

    private int[] keys = new int[8];
    private int size;

    public MinHeap() {
    }

    /** Put at the end, then swap upward while smaller than the parent: O(log n). */
    public void insert(int key) {
        if (size == keys.length) {
            keys = Arrays.copyOf(keys, size * 2);
        }
        int i = size++;
        keys[i] = key;
        while (i > 0 && keys[(i - 1) / 2] > keys[i]) {
            swap(i, (i - 1) / 2);
            i = (i - 1) / 2;
        }
    }

    /** Smallest key without removing it. @throws IllegalStateException if empty */
    public int peek() {
        if (size == 0) {
            throw new IllegalStateException("heap is empty");
        }
        return keys[0];
    }

    /** Move the last key to the root, then swap downward with the smaller child: O(log n). */
    public int poll() {
        int min = peek();
        keys[0] = keys[--size];
        int i = 0;
        while (true) {
            int smallest = i;
            int left = 2 * i + 1;
            int right = left + 1;
            if (left < size && keys[left] < keys[smallest]) {
                smallest = left;
            }
            if (right < size && keys[right] < keys[smallest]) {
                smallest = right;
            }
            if (smallest == i) {
                return min;
            }
            swap(i, smallest);
            i = smallest;
        }
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size() == 0;
    }

    private void swap(int a, int b) {
        int t = keys[a];
        keys[a] = keys[b];
        keys[b] = t;
    }
}
