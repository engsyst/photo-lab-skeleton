package org.threads.photolab;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Creating and closing thread pools. */
final class Pools {
    private Pools() {
    }

    /** Fixed pool whose threads are named prefix-1, prefix-2, ... (given). */
    static ExecutorService fixed(String prefix, int threads) {
        return Executors.newFixedThreadPool(threads, new NamedThreadFactory(prefix));
    }

    /**
     * Shuts the pool down in an orderly way, so that the program can end.
     * Returns when the pool has terminated.
     */
    static void close(ExecutorService pool) {
        //  TODO (student): orderly shutdown:
        //    1. shutdown()
        //    2. awaitTermination(...) for a short time
        //    3. if the pool did not terminate: shutdownNow() and wait again
        //    4. do not lose the interrupt if awaitTermination is interrupted
        pool.shutdownNow(); // crude placeholder: replace by the steps above
    }
}
