package org.threads.photolab;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Part 2: runs the whole batch asynchronously. */
final class BatchRunner {
    private BatchRunner() {
    }

    /**
     * Starts ALL images at once and waits ONCE, at the very end.
     * <ul>
     *   <li>if {@code verbose}, print "Progress: image N finished (STATUS)" as soon as each image
     *       is finished (use thenAccept; the order of these lines is not the order of the ids);</li>
     *   <li>combine the futures with allOf(...);</li>
     *   <li>the reports in the result must be in the order of the image ids.</li>
     * </ul>
     */
    static BatchResult runAsync(Config cfg, int images, boolean verbose) {
        //  TODO (student): call Pipeline.process for every id (all at once), print the progress
        //  lines with thenAccept, wait once for allOf(...), measure the total time,
        //  and return the reports in id order.
        return new BatchResult(List.of(), 0);
    }
}
