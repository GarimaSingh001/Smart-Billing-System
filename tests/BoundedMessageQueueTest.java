import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import util.BoundedMessageQueue;

/** Exercises bounded producer-consumer transfer and queue shutdown behavior. */
public final class BoundedMessageQueueTest {
    private BoundedMessageQueueTest() { }

    public static void main(String[] args) throws Exception {
        BoundedMessageQueue<Integer> queue = new BoundedMessageQueue<>(2);
        List<Integer> received = new ArrayList<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread producer = new Thread(() -> {
            try {
                for (int value = 1; value <= 5; value++) queue.put(value);
                queue.close();
            } catch (Throwable error) {
                failure.set(error);
            }
        });
        Thread consumer = new Thread(() -> {
            try {
                Integer value;
                while ((value = queue.take()) != null) received.add(value);
            } catch (Throwable error) {
                failure.set(error);
            }
        });
        producer.start();
        consumer.start();
        producer.join(3000);
        consumer.join(3000);
        check(!producer.isAlive() && !consumer.isAlive(), "producer and consumer finish after close");
        check(failure.get() == null, "threads complete without exceptions");
        check(received.equals(List.of(1, 2, 3, 4, 5)), "bounded queue preserves every item in FIFO order");

        BoundedMessageQueue<String> closed = new BoundedMessageQueue<>(1);
        closed.close();
        check(closed.take() == null, "closed and drained queue signals end of input");
        try { closed.put("late"); throw new AssertionError("Closed queue accepted an item"); }
        catch (IllegalStateException expected) { }
        try { new BoundedMessageQueue<>(0); throw new AssertionError("Zero capacity accepted"); }
        catch (IllegalArgumentException expected) { }
        System.out.println("PASS: BoundedMessageQueueTest (6 checks)");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
