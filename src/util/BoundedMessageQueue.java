package util;

import java.util.ArrayDeque;
import java.util.Queue;

/** Small bounded blocking queue implemented with intrinsic monitor methods for teaching. */
public final class BoundedMessageQueue<T> {
    private final Queue<T> items = new ArrayDeque<>();
    private final int capacity;
    private boolean closed;

    public BoundedMessageQueue(int capacity) {
        if (capacity <= 0) throw new IllegalArgumentException("Capacity must be positive.");
        this.capacity = capacity;
    }

    /** Waits while full; closing wakes producers and prevents further writes. */
    public synchronized void put(T item) throws InterruptedException {
        if (item == null) throw new IllegalArgumentException("Queue items cannot be null.");
        while (items.size() == capacity && !closed) wait();
        if (closed) throw new IllegalStateException("Queue is closed.");
        items.add(item);
        notifyAll();
    }

    /** Waits while empty; returns null after close and after queued items are consumed. */
    public synchronized T take() throws InterruptedException {
        while (items.isEmpty() && !closed) wait();
        if (items.isEmpty()) return null;
        T item = items.remove();
        notifyAll();
        return item;
    }

    /** Closes the queue and wakes threads waiting to put or take. */
    public synchronized void close() {
        closed = true;
        notifyAll();
    }
}
