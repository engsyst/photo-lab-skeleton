package org.threads.photolab;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;

/**
 * Data parallelism: one image is split into strips of rows; every strip is one task.
 * All strips read the same source array and write to different rows of the same
 * destination array, so no synchronization is needed.
 */
final class ParallelFilter {
    private ParallelFilter() {
    }

    /**
     * Splits {@code height} rows into at most {@code strips} almost equal parts.
     *
     * @return boundaries b[0..n]: strip i covers rows [b[i], b[i+1]); b[0] = 0, b[n] = height;
     *         n = min(strips, height), strip sizes differ by at most one row
     */
    static int[] splitRows(int height, int strips) {
        //  TODO (student): compute the strip boundaries (see the description above).
        //  Think about: strips > height, height not divisible by strips, int overflow.
        return new int[]{0, height}; // placeholder: a single strip
    }

    /**
     * Part 1 (blocking): filters the image with strips running in {@code pool}
     * and returns when all strips are done.
     */
    static ImageData apply(ImageData src, Filter filter, ExecutorService pool, int strips)
            throws InterruptedException, ExecutionException {
        ImageData dst = new ImageData(src.width, src.height);
        //  TODO (student): split the rows (splitRows), submit one task per strip to 'pool'
        //  (each task: filter.apply(..., from, to)), then wait for ALL strips.
        //  The placeholder below filters everything in the calling thread (correct, but not parallel).
        filter.apply(src.pixels, dst.pixels, src.width, src.height, 0, src.height);
        return dst;
    }

    /**
     * Part 2 (non-blocking): the same, but returns immediately. The future completes with the
     * result image when all strips are done. Must not call get() or join().
     */
    static CompletableFuture<ImageData> applyAsync(ImageData src, Filter filter, Executor pool, int strips) {
        ImageData dst = new ImageData(src.width, src.height);
        //  TODO (student): one runAsync(..., pool) per strip, combine with allOf(...),
        //  and complete with 'dst'. No blocking calls!
        //  The placeholder below filters in the calling thread and returns a completed future.
        filter.apply(src.pixels, dst.pixels, src.width, src.height, 0, src.height);
        return CompletableFuture.completedFuture(dst);
    }
}
