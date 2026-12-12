package edu.javalab.campusledger.lab;

import java.util.Random;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public final class ThreadExperiment {
    private ThreadExperiment() { }

    // The caller runs this on the generator thread. Each route has its own worker.
    public static void run(Consumer<String> display) throws InterruptedException, ExecutionException {
        ExecutorService squares = Executors.newSingleThreadExecutor(task -> new Thread(task, "square-worker"));
        ExecutorService cubes = Executors.newSingleThreadExecutor(task -> new Thread(task, "cube-worker"));
        Random random = new Random();
        try {
            for (int turn = 0; turn < 6; turn++) {
                int number = 2 * random.nextInt(50) + turn % 2;
                if (number % 2 == 0) {
                    int result = squares.submit(() -> number * number).get();
                    display.accept(number + "² = " + result + "  ·  square worker");
                } else {
                    int result = cubes.submit(() -> number * number * number).get();
                    display.accept(number + "³ = " + result + "  ·  cube worker");
                }
                if (turn < 5) {
                    Thread.sleep(1000);
                }
            }
        } finally {
            squares.shutdownNow();
            cubes.shutdownNow();
        }
    }
}
