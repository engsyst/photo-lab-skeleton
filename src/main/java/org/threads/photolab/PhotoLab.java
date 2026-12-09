package org.threads.photolab;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;

/**
 * Photo Lab: experiment driver (given).
 *
 * Arguments (any combination):
 *   part1 part2 part3   parts to run (default: part1 part2)
 *   size=N              image size N x N pixels (default 2000)
 *   images=N            number of images (default 24)
 *   repeats=N           measured runs per configuration, the median is reported (default 5)
 *
 * Use -Xmx2g or more with the default size: all images of Part 2 are in flight at once.
 */
public class PhotoLab {

    static final Filter FILTER = new BoxBlurFilter(2);
    static final long TIMEOUT_MS = 2000;
    static final int IO_THREADS = 8;

    static int size = 2000;
    static int images = 24;
    static int repeats = 5;

    record Run(long ms, boolean ok) {
    }

    record Measure(long medianMs, boolean allCorrect) {
    }

    public static void main(String[] args) throws Exception {
        List<String> a = Arrays.asList(args);
        for (String arg : args) {
            if (arg.startsWith("size="))    size = Integer.parseInt(arg.substring(5));
            if (arg.startsWith("images="))  images = Integer.parseInt(arg.substring(7));
            if (arg.startsWith("repeats=")) repeats = Integer.parseInt(arg.substring(8));
        }
        boolean any = a.contains("part1") || a.contains("part2") || a.contains("part3");

        int cores = Runtime.getRuntime().availableProcessors();
        System.out.println("Processors: " + cores);
        System.out.printf("Images: %d of %d x %d, repeats: %d, filter: box blur%n", images, size, size, repeats);

        ImageSource source = new ImageSource(size, size);
        int[] ref = reference(source);
        System.out.println("Reference checksums computed for " + countReference(ref.length) + " images.");

        if (!any || a.contains("part1")) part1(source, ref, cores);
        if (!any || a.contains("part2")) part2(source, ref, cores);
        if (a.contains("part3")) part3(source, ref, cores);
    }

    // ------------------------------------------------------------------
    // Reference (single-threaded, no pool, no I/O delays)
    // ------------------------------------------------------------------
    static int[] reference(ImageSource source) {
        int[] ref = new int[images];
        for (int id = 0; id < images; id++) {
            if (ImageSource.isCorrupted(id)) continue;
            ImageData img = source.generate(id);
            ImageData out = new ImageData(img.width, img.height);
            FILTER.apply(img.pixels, out.pixels, img.width, img.height, 0, img.height);
            ref[id] = out.checksum();
        }
        return ref;
    }

    static int countReference(int n) {
        int c = 0;
        for (int id = 0; id < n; id++) if (!ImageSource.isCorrupted(id)) c++;
        return c;
    }

    // ------------------------------------------------------------------
    // Part 1
    // ------------------------------------------------------------------
    static void part1(ImageSource source, int[] ref, int cores) throws Exception {
        System.out.println("\n=== Part 1: one image, strips ===");
        ImageData img = source.generate(0);

        Measure seq = measure(() -> timed(() -> {
            ImageData out = new ImageData(img.width, img.height);
            FILTER.apply(img.pixels, out.pixels, img.width, img.height, 0, img.height);
            return out.checksum() == ref[0];
        }));
        System.out.printf("Sequential (no pool): %d ms%n%n", seq.medianMs());

        System.out.println("Experiment 1: pool size, strips = 4 x pool size");
        System.out.printf("%-12s | %-6s | %-8s | %-8s | %s%n", "Pool threads", "Strips", "Time, ms", "Speed-up", "Correct");
        for (int threads : new int[]{1, 2, 4, 8, 16}) {
            int strips = 4 * threads;
            ExecutorService pool = Pools.fixed("compute", threads);
            try {
                Measure m = measure(() -> timed(() -> ParallelFilter.apply(img, FILTER, pool, strips).checksum() == ref[0]));
                printPart1Row(threads, strips, m, seq);
            } finally {
                Pools.close(pool);
            }
        }

        System.out.println("\nExperiment 2: pool = " + cores + " threads, number of strips varies");
        System.out.printf("%-12s | %-6s | %-8s | %-8s | %s%n", "Pool threads", "Strips", "Time, ms", "Speed-up", "Correct");
        ExecutorService pool = Pools.fixed("compute", cores);
        try {
            for (int strips : new int[]{1, 4, 16, 64, 256, 2000}) {
                Measure m = measure(() -> timed(() -> ParallelFilter.apply(img, FILTER, pool, strips).checksum() == ref[0]));
                printPart1Row(cores, strips, m, seq);
            }
        } finally {
            Pools.close(pool);
        }
    }

    static void printPart1Row(int threads, int strips, Measure m, Measure seq) {
        System.out.printf("%-12d | %-6d | %-8d | %-8.1f | %s%n", threads, strips, m.medianMs(),
                (double) seq.medianMs() / Math.max(1, m.medianMs()), m.allCorrect() ? "yes" : "NO");
    }

    // ------------------------------------------------------------------
    // Part 2
    // ------------------------------------------------------------------
    static void part2(ImageSource source, int[] ref, int cores) throws Exception {
        System.out.println("\n=== Part 2: async batch ===");
        int strips = Math.max(4, 4 * cores);

        // One detailed run: stage log, progress lines and the final report.
        BatchResult detailed = runS3(source, strips, IO_THREADS, cores, true);
        System.out.println();
        printFinalReport(detailed, ref);

        // Strategy comparison (medians).
        Measure s1 = measure(() -> {
            BatchResult r = SequentialRunner.run(config(source, strips, null, null), images, null);
            return new Run(r.totalMs(), verify(r, ref, false));
        });
        ExecutorService pool = Pools.fixed("compute", cores);
        Measure s2;
        try {
            s2 = measure(() -> {
                BatchResult r = SequentialRunner.run(config(source, strips, null, pool), images, pool);
                return new Run(r.totalMs(), verify(r, ref, false));
            });
        } finally {
            Pools.close(pool);
        }
        Measure s3 = measure(() -> {
            BatchResult r = runS3(source, strips, IO_THREADS, cores, false);
            return new Run(r.totalMs(), verify(r, ref, true));
        });

        System.out.printf("| %-33s | %-14s | %-7s |%n", "Strategy", "Total time, ms", "Correct");
        System.out.printf("| %-33s | %-14d | %-7s |%n", "S1: sequential", s1.medianMs(), yes(s1));
        System.out.printf("| %-33s | %-14d | %-7s |%n", "S2: sequential, strips in a pool", s2.medianMs(), yes(s2));
        System.out.printf("| %-33s | %-14d | %-7s |%n", "S3: asynchronous batch", s3.medianMs(), yes(s3));
        System.out.println("(S1 and S2 wait the full " + ImageSource.SLOW_LOAD_MS
                + " ms for image " + ImageSource.SLOW_ID + "; S3 gives up after " + TIMEOUT_MS + " ms.)");
    }

    /** Runs S3 with its own pools and closes them afterwards. */
    static BatchResult runS3(ImageSource source, int strips, int ioThreads, int computeThreads, boolean verbose) {
        ExecutorService io = Pools.fixed("io", ioThreads);
        ExecutorService compute = Pools.fixed("compute", computeThreads);
        try {
            return BatchRunner.runAsync(config(source, strips, io, compute), images, verbose);
        } finally {
            // image 5 is still sleeping in its load: close() interrupts it after a short wait
            Pools.close(io);
            Pools.close(compute);
        }
    }

    static Config config(ImageSource source, int strips, ExecutorService io, ExecutorService compute) {
        return new Config(source, FILTER, io, compute, strips, TIMEOUT_MS);
    }

    static void printFinalReport(BatchResult r, int[] ref) {
        List<Integer> failed = new ArrayList<>();
        List<Integer> timedOut = new ArrayList<>();
        int ok = 0;
        ImageReport fastest = null;
        ImageReport slowest = null;
        for (ImageReport rep : r.reports()) {
            switch (rep.status()) {
                case OK -> ok++;
                case FAILED -> failed.add(rep.id());
                case TIMED_OUT -> timedOut.add(rep.id());
            }
            if (rep.status() == ImageReport.Status.OK && (fastest == null || rep.millis() < fastest.millis())) fastest = rep;
            if (slowest == null || rep.millis() > slowest.millis()) slowest = rep;
        }
        System.out.println("Final report (in id order):");
        for (ImageReport rep : r.reports()) {
            System.out.printf("  image %2d: %-9s %5d ms  threads=%s %s%n", rep.id(), rep.status(), rep.millis(),
                    new java.util.TreeSet<>(rep.threads()), rep.detail());
        }
        System.out.printf("OK: %d, FAILED: %d %s, TIMED_OUT: %d %s%n", ok, failed.size(), failed, timedOut.size(), timedOut);
        System.out.printf("Total time: %d ms, throughput: %.1f images/s%n", r.totalMs(),
                r.reports().size() * 1000.0 / Math.max(1, r.totalMs()));
        if (fastest != null) System.out.printf("Fastest: image %d (%d ms)%n", fastest.id(), fastest.millis());
        if (slowest != null) System.out.printf("Slowest: image %d (%d ms, %s)%n", slowest.id(), slowest.millis(), slowest.status());
        System.out.println("All checksums match: " + (checksumsOk(r, ref) ? "yes" : "NO"));
    }

    // ------------------------------------------------------------------
    // Part 3
    // ------------------------------------------------------------------
    static void part3(ImageSource source, int[] ref, int cores) throws Exception {
        System.out.println("\n=== Part 3: pools and pitfalls ===");
        int strips = Math.max(4, 4 * cores);

        System.out.println("\nOrganization of the pools (median of " + repeats + " runs)");
        System.out.printf("%-34s | %-9s | %-3s | %-6s | %-9s | %s%n",
                "Organization", "Total, ms", "OK", "Failed", "Timed out", "Checksums ok");
        part3Row("one shared pool (" + cores + " threads)", source, ref, strips, 0, cores);
        for (int io : new int[]{2, 8, 32}) {
            part3Row("separate: io " + io + ", compute " + cores, source, ref, strips, io, cores);
        }

        System.out.println("\nStarvation deadlock (pool with ONE thread, strips submitted to the same pool)");
        ImageData img = source.generate(0);
        StarvationDemo.Outcome bug = StarvationDemo.starve(img, FILTER, 4, 2000);
        System.out.println("Blocking stage in the same pool: " + describe(bug));
        System.out.println("Fix 1, non-blocking chain:       " + describe(StarvationDemo.fixNonBlocking(img, FILTER, 4, 5000)));
        System.out.println("Fix 2, separate pools:           " + describe(StarvationDemo.fixSeparatePools(img, FILTER, 4, cores, 5000)));
    }

    static String describe(StarvationDemo.Outcome o) {
        return o.finished() ? "finished in " + o.millis() + " ms" : "DID NOT FINISH within " + o.millis() + " ms (hang)";
    }

    /** ioThreads == 0 means: one shared pool for all stages. */
    static void part3Row(String name, ImageSource source, int[] ref, int strips, int ioThreads, int computeThreads)
            throws Exception {
        long[] ok = new long[3];
        boolean[] checks = {true};
        Measure m = measure(() -> {
            BatchResult r;
            if (ioThreads == 0) {
                ExecutorService shared = Pools.fixed("shared", computeThreads);
                try {
                    r = BatchRunner.runAsync(config(source, strips, shared, shared), images, false);
                } finally {
                    Pools.close(shared);
                }
            } else {
                r = runS3(source, strips, ioThreads, computeThreads, false);
            }
            ok[0] = r.reports().stream().filter(x -> x.status() == ImageReport.Status.OK).count();
            ok[1] = r.reports().stream().filter(x -> x.status() == ImageReport.Status.FAILED).count();
            ok[2] = r.reports().stream().filter(x -> x.status() == ImageReport.Status.TIMED_OUT).count();
            return new Run(r.totalMs(), checksumsOk(r, ref));
        });
        System.out.printf("%-34s | %-9d | %-3d | %-6d | %-9d | %s%n", name, m.medianMs(), ok[0], ok[1], ok[2],
                m.allCorrect() ? "yes" : "NO");
    }

    // ------------------------------------------------------------------
    // Verification and measuring helpers
    // ------------------------------------------------------------------

    /** Expected status of an image. Only the async strategy can time out. */
    static ImageReport.Status expected(int id, boolean async) {
        if (ImageSource.isCorrupted(id)) return ImageReport.Status.FAILED;
        if (ImageSource.isSlow(id) && async) return ImageReport.Status.TIMED_OUT;
        return ImageReport.Status.OK;
    }

    /** Statuses as expected and every OK image has the reference checksum. */
    static boolean verify(BatchResult r, int[] ref, boolean async) {
        boolean ok = checksumsOk(r, ref);
        for (ImageReport rep : r.reports()) {
            if (rep.status() != expected(rep.id(), async)) {
                System.out.printf("  MISMATCH image %d: expected %s, got %s (%s)%n",
                        rep.id(), expected(rep.id(), async), rep.status(), rep.detail());
                ok = false;
            }
        }
        return ok;
    }

    static boolean checksumsOk(BatchResult r, int[] ref) {
        if (r.reports().size() != images) return false;   // a missing report is never "correct"
        for (ImageReport rep : r.reports()) {
            if (rep.status() == ImageReport.Status.OK && rep.checksum() != ref[rep.id()]) return false;
        }
        return true;
    }

    static Run timed(Callable<Boolean> body) throws Exception {
        long start = System.nanoTime();
        boolean ok = body.call();
        return new Run((System.nanoTime() - start) / 1_000_000, ok);
    }

    /** One warm-up run (ignored), then {@code repeats} measured runs; reports the median. */
    static Measure measure(Callable<Run> run) throws Exception {
        run.call();
        long[] times = new long[repeats];
        boolean allOk = true;
        for (int i = 0; i < repeats; i++) {
            Run r = run.call();
            times[i] = r.ms();
            allOk &= r.ok();
        }
        Arrays.sort(times);
        return new Measure(times[times.length / 2], allOk);
    }

    static String yes(Measure m) {
        return m.allCorrect() ? "yes" : "NO";
    }

}
