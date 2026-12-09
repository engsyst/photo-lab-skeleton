package org.threads.photolab;

import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** The asynchronous pipeline of one image: load -> filter -> save -> report. */
final class Pipeline {
    private Pipeline() {
    }

    /**
     * Starts processing one image and returns immediately.
     * <ul>
     *   <li>load in {@code cfg.io()}, filter in {@code cfg.compute()} (strips), save in {@code cfg.io()};</li>
     *   <li>no get()/join() inside the chain;</li>
     *   <li>the whole chain is limited to {@code cfg.timeoutMs()};</li>
     *   <li>the returned future NEVER completes exceptionally: failures become reports
     *       with status FAILED or TIMED_OUT;</li>
     *   <li>if {@code verbose}, print which thread finished which stage.</li>
     * </ul>
     */
    static CompletableFuture<ImageReport> process(int id, Config cfg, boolean verbose) {
        //  TODO (student): build the chain
        //    supplyAsync(load, io) -> thenCompose(filter via ParallelFilter.applyAsync, compute)
        //    -> thenApplyAsync(save, io) -> orTimeout(...) -> handle(...)
        //  and turn the outcome (value or exception) into an ImageReport with report(...).
        //  Optional: use 'log(verbose, id, "...")' to show which thread finished which stage.
        return CompletableFuture.completedFuture(
                new ImageReport(id, ImageReport.Status.FAILED, 0, 0, Set.of(), "not implemented"));
    }

    /**
     * Turns the outcome of the chain into a report.
     * {@code error} is null on success. It may be wrapped in a CompletionException.
     */
    static ImageReport report(int id, ImageData out, Throwable error, long startNanos, Set<String> threads) {
        long millis = (System.nanoTime() - startNanos) / 1_000_000;
        if (error == null) {
            return new ImageReport(id, ImageReport.Status.OK, out.checksum(), millis, threads, "");
        }
        Throwable cause = error;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof TimeoutException) {
            return new ImageReport(id, ImageReport.Status.TIMED_OUT, 0, millis, threads, "timeout");
        }
        if (cause instanceof CorruptedImageException) {
            return new ImageReport(id, ImageReport.Status.FAILED, 0, millis, threads, "corrupted");
        }
        return new ImageReport(id, ImageReport.Status.FAILED, 0, millis, threads, String.valueOf(cause));
    }

    /** Prints "[thread] image N: what" (given). */
    static void log(boolean verbose, int id, String what) {
        if (verbose) {
            System.out.printf("[%s] image %2d: %s%n", Thread.currentThread().getName(), id, what);
        }
    }
}
