package util;

/** Runs a short bounded-queue producer/consumer example for the concurrency viva. */
public final class ProducerConsumerDemo {
    private ProducerConsumerDemo() { }

    public static void run() {
        BoundedMessageQueue<String> queue = new BoundedMessageQueue<>(2);
        Thread producer = new Thread(() -> {
            try {
                for (int number = 1; number <= 5; number++) {
                    String message = "stock-check-" + number;
                    System.out.println("Producing: " + message);
                    queue.put(message);
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            } finally {
                queue.close();
            }
        }, "demo-producer");
        Thread consumer = new Thread(() -> {
            try {
                String message;
                while ((message = queue.take()) != null) {
                    System.out.println("Consumed: " + message);
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }, "demo-consumer");

        producer.start();
        consumer.start();
        try {
            producer.join();
            consumer.join();
        } catch (InterruptedException interrupted) {
            producer.interrupt();
            consumer.interrupt();
            Thread.currentThread().interrupt();
        }
    }
}
