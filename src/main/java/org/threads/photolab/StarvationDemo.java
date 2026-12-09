package org.threads.photolab;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Part 3: pool starvation deadlock and two ways to fix it. */
final class StarvationDemo {
    private StarvationDemo() {
    }

    record Outcome(boolean finished, long millis) {
    }

    /**
     * The BUG. Run {@link ParallelFilter#apply} (which submits strips and BLOCKS in get())
     * as a task of a pool with ONE thread, using the same pool for the strips.
     * Wait at most {@code waitMs}. Return whether it finished. If it did not, print the stack
     * of the pool thread with {@link #printStacks(String)} and always release the pool
     * (shutdownNow) so that the program can end.
     */
    static Outcome starve(ImageData img, Filter filter, int strips, long waitMs) throws Exception {
        //  TODO (student): reproduce the starvation (see the description above).
        return new Outcome(false, 0);
    }

    /**
     * FIX 1: make the stage non-blocking. Same single-thread pool, but use
     * {@link ParallelFilter#applyAsync} inside a CompletableFuture chain (thenCompose).
     */
    static Outcome fixNonBlocking(ImageData img, Filter filter, int strips, long waitMs) throws Exception {
        //  TODO (student): FIX 1 (see the description above).
        return new Outcome(false, 0);
    }

    /**
     * FIX 2: change the organization of the pools. The blocking stage runs in a
     * 1-thread "coordinator" pool, the strips run in a separate "workers" pool.
     */
    static Outcome fixSeparatePools(ImageData img, Filter filter, int strips, int workers, long waitMs)
            throws Exception {
        //  TODO (student): FIX 2 (see the description above).
        return new Outcome(false, 0);
    }

    /** Prints the top of the stack of every thread whose name starts with {@code prefix} (given). */
    static void printStacks(String prefix) {
        for (Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
            if (!e.getKey().getName().startsWith(prefix)) continue;
            System.out.println("  Thread " + e.getKey().getName() + " is " + e.getKey().getState() + ", stack:");
            StackTraceElement[] stack = e.getValue();
            for (int i = 0; i < Math.min(8, stack.length); i++) {
                System.out.println("      at " + stack[i]);
            }
        }
    }
}
