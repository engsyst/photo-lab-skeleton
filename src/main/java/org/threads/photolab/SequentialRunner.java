package org.threads.photolab;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;

/**
 * Strategies S1 and S2: images are processed one after another, no timeout is possible
 * (the slow image is simply waited for).
 */
final class SequentialRunner {
    private SequentialRunner() {
    }

    /**
     * Processes the images one after another.
     *
     * @param pool  null = S1 (each image filtered by the calling thread, single-threaded);
     *              otherwise = S2 (each image filtered in strips by this pool, Part 1)
     */
    static BatchResult run(Config cfg, int images, ExecutorService pool) {
        long start = System.nanoTime();
        List<ImageReport> reports = new ArrayList<>();
        for (int id = 0; id < images; id++) {
            reports.add(processOne(id, cfg, pool));
        }
        long totalMs = (System.nanoTime() - start) / 1_000_000;
        return new BatchResult(reports, totalMs);
    }

    private static ImageReport processOne(int id, Config cfg, ExecutorService pool) {
        long start = System.nanoTime();
        //  TODO (student): load the image, filter it (pool == null: whole image in this thread;
        //  otherwise ParallelFilter.apply with the pool), save it, and build the report with
        //  Pipeline.report(...). A failing image (exception) must give a FAILED report,
        //  not stop the batch.
        return new ImageReport(id, ImageReport.Status.FAILED, 0, 0, Set.of(), "not implemented");
    }
}
