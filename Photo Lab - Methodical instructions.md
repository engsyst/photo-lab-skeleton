# Photo Lab: Data Parallelism with Thread Pools and Async Pipelines

## Objective

Combine data parallelism (splitting one image into strips) with thread pools and asynchronous composition (`CompletableFuture`) to process a batch of images with non-blocking stages, error handling and timeouts.

## Task description

A photo studio has a batch of large photos to process. Every photo goes through a pipeline: **load → apply filter → save→ report**. Loading and saving are slow (disk and network latency), filtering is CPU-bound. Some files are corrupted, and one photo is so slow to load that the studio refuses to wait for it.

Build the pipeline in three steps:

1. **Part 1:** filter *one* image in parallel, with the image split into strips that run in a thread pool (data parallelism).
2. **Part 2:** process the *whole batch* asynchronously, so many images are in flight at once and failures and timeouts are handled per image without stopping the batch.
3. **Part 3 (extension):** investigate how pools should be organized: one shared pool against separate pools for I/O and computing, and the starvation deadlock.

Reuse the filter you implemented in Practice 03. A simple blur filter is acceptable if you did not get a suitable one.

## Classes

| Class | Status in the skeleton | Role |
|---|---|---|
| `PhotoLab` | given | experiment driver, reference checksums, medians, verification, tables |
| `ImageData`, `Filter`, `BoxBlurFilter`, `ImageSource`, `ImageReport`, `Config`, `BatchResult`, `CorruptedImageException` | given | data, simulated disk, filter |
| `NamedThreadFactory` | student | named threads `prefix-N` |
| `Pools` | student (`close`) | orderly pool shutdown (`fixed` is given) |
| `ParallelFilter` | student | `splitRows`, `apply` (Part 1, blocking), `applyAsync` (Part 2, non-blocking) |
| `Pipeline` | student (`process`) | `CompletableFuture` chain of one image (`report`, `log` are given) |
| `BatchRunner` | student | all images at once, progress, `allOf`, ordered reports |
| `SequentialRunner` | student (`processOne`) | strategies S1 and S2 |
| `StarvationDemo` | student (extension) | starvation deadlock and two fixes (`printStacks` is given) |

- `ImageData`: width, height, `int[] pixels` (the packed `0xAARRGGBB` format from Practice 03).
- `Filter` (interface): `void apply(int[] src, int[] dst, int width, int height, int fromRow, int toRow)` computes the rows `[fromRow, toRow)` of the result.
- `ImageSource`: simulates the disk. `load(int id)` creates a synthetic image from the id (so no input files are needed), sleeps to simulate I/O, and may throw `CorruptedImageException`. `save(int id, ImageData)` sleeps to simulate I/O.
- `ParallelFilter`: splits an image into strips and runs them in a pool (Part 1).
- `ImageReport`: id, status (`OK`, `FAILED`, `TIMED_OUT`), checksum, total time, pool threads used.
- `PhotoLab`: `main`, runs the experiments, verifies the result and prints the statistics.

## Requirements

### Common rules

1. Images are synthetic: `WIDTH = HEIGHT = 2000` pixels (4 MP), `IMAGES = 24`, identified by ids 0 to 23.
2. Simulated I/O: loading sleeps 100–200 ms, saving sleeps 50–100 ms (random, seeded by the image id so the runs are reproducible).
3. Failures are deterministic, so the results can be checked:
   - images with `id % 7 == 3` (ids 3, 10, 17) are **corrupted** and throw an exception on load;
   - image 5 is **very slow**: its loading takes 5 seconds.
4. All pools must use a custom `ThreadFactory` with meaningful names (`io-1`, `compute-1`, …). Log which thread performed each stage.
5. All pools must be shut down properly (`shutdown()`, `awaitTermination()`). The program must end by itself after `main` finishes.
6. Do **not** use parallel streams, the common fork-join pool for your own tasks, or global locks around the output array.
7. Measure each configuration at least 5 times and use the **median**. Ignore the first (warm-up) run.

### Correctness check

8. Before the experiments, compute a **reference result** for each image: single-threaded, no pool, and store its checksum (for example `Arrays.hashCode(pixels)`).
9. Every parallel result must have the same checksum as the reference. A run is correct only if all checksums match.

### Part 1: One image, many strips (3 points)

10. Implement `ParallelFilter.apply(ImageData, Filter, ExecutorService, int strips)`. It splits the rows into `strips` almost equal parts, submits every strip as a task to the pool, waits for all of them, and returns the result image.
11. All strips read the same source array and write to **different rows** of the same destination array. No synchronization is allowed inside the strip tasks.
12. Experiment 1: a fixed pool of 1, 2, 4, 8 and 16 threads and `strips = 4 × poolSize`. Record the time and the speed-up relative to the sequential version.
13. Experiment 2: a fixed pool with as many threads as CPU cores, and `strips` = 1, 4, 16, 64, 256 and 2000 (one row per task). Record the times.
14. Present the results of both experiments in tables and plot a graph. Explain them.

### Part 2: The whole batch, asynchronously (4 points)

15. Implement the pipeline for one image as a chain of `CompletableFuture` stages: load in the I/O pool, filter in the compute pool (use Part 1: every strip is `runAsync`, combined with `allOf`, and the filter stage returns a future), and save in the I/O pool and report statistic.
16. The stages must **not block**: do not call `get()` or `join()` inside the chain. Only `main` waits, once, at the very end.
17. Handle failures **per image**: a failed or timed-out image must produce an `ImageReport` with status `FAILED` or `TIMED_OUT` (use `handle` or `exceptionally`). The future of each image must never complete exceptionally. A broken image must not stop the others.
18. Limit the time of each image to 2 seconds (`orTimeout` or `completeOnTimeout`).
19. Start all 24 images at once and combine their futures with `allOf`. After it completes, print the final report **in the order of the image ids**: the number of `OK`, `FAILED` and `TIMED_OUT` images, the total time, the fastest and the slowest image, and the throughput in images per second.
20. Print a progress line (`thenAccept`) as soon as each image is finished. The order of these lines is in general *not* the order of the ids.
21. Compare three strategies in a table:

| Strategy | Total time, ms | Correct |
| --- | --- | --- |
| S1: images one after another, each single-threaded |  |  |
| S2: images one after another, each filtered in strips (Part 1) |  |  |
| S3: asynchronous batch (Part 2) |  |  |

### Part 3: Pools and pitfalls (extension, 3 points)

22. Compare two organizations of the async pipeline: (a) one shared pool for all stages, (b) a separate I/O pool and a compute pool. Try several sizes of the I/O pool (2, 8, 32) and explain the effect on the total time.
23. Reproduce a **pool starvation deadlock**: run the filter stage in a *single-thread* pool where the stage submits the strips to **the same pool** and blocks with `get()` until they are ready. Show that the program hangs, detect it with a thread dump (`jstack`) or a timeout, and explain what every thread is waiting for.
24. Fix the starvation in two different ways and explain each: by making the stage non-blocking, and by changing the organization of the pools.

## Expected output example

```
Processors: 8
Reference checksums computed for 24 images.

=== Part 1: one image, strips ===
Pool threads | Strips | Time, ms | Speed-up | Correct
1            | 4      | 410      | 1.0      | yes
4            | 16     | 118      | 3.5      | yes
8            | 32     | 70       | 5.9      | yes

Strips (pool = 8) | Time, ms
1                 | 395
16                | 76
256               | 72
2000              | 105

=== Part 2: async batch ===
[io-3]      image  0: loaded
[compute-2] image  0: filtered strip 3/16
...
Progress: image 14 finished (OK)
Progress: image  3 finished (FAILED: corrupted)
...
Progress: image  5 finished (TIMED_OUT)

Final report (in id order):
OK: 20, FAILED: 3 (3, 10, 17), TIMED_OUT: 1 (5)
Total time: 2190 ms, throughput: 9.1 images/s
Fastest: image 8 (260 ms), slowest: image 5 (2000 ms, timed out)
All checksums match: yes

| Strategy                          | Total time, ms | Correct |
| S1: sequential                    | 8200           | yes     |
| S2: sequential, strips in a pool  | 3500           | yes     |
| S3: asynchronous batch            | 2190           | yes     |
```

*The numbers are illustrative; exact values depend on the machine. The relations are what matters: S3 is faster than S2, and S2 is faster than S1. The total time of S3 is limited by the 2 s timeout of image 5, so it cannot go much below that.*

## Questions for discussion

1. Strip tasks write to the same destination array without locks. Why is that correct? Which condition must hold?
2. Why is it safe to read the result array in `main` after all the strips are done? Which guarantee gives you this?
3. Which parts of the work stay sequential in Part 1 (splitting, merging, waiting)? How do they limit the speed-up (compare with Amdahl's law, Practice 03 question 9)?
4. In Practice 03 (question 13) one row per thread was a disaster. Why is one row per *task* in a pool much better, but still slower than 16–256 strips? Why does the time with 1 strip not improve at all with more threads?
5. Why does a pool larger than the number of cores help in the load and save stages but not in the filter stage?
6. What is the difference between `thenApply` and `thenCompose`? Why does the filter stage need `thenCompose`?
7. What is the difference between `thenApply` and `thenApplyAsync`? On which thread does each stage run?
8. Why is it a bad idea to call `get()` or `join()` inside a stage? What can happen in a small pool?
9. Does `orTimeout` stop the slow loading of image 5? What happens to the work and to the thread that runs it after the timeout?
10. What is the difference between `exceptionally` and `handle`? What does `allOf` do if one of the futures fails, and why does your design avoid this case?
11. Why are the progress lines in a different order than the image ids? How did you make the final report ordered?
12. Why is the first measured run slower than the following ones? Why do we use the median?
13. What happens if you forget `shutdown()`? What is the difference between `shutdown()` and `shutdownNow()`?
14. *(Extension)* Explain the starvation deadlock: which thread waits for which task, and why can the task never run? How is it related to the deadlocks from the cinema task?
15. *(Extension)* How would you choose the size of the I/O pool and the compute pool for a real service?

## Report requirements

The report must be self-contained: a reader who has not seen the assignment must understand what you did and be able to check your results. It must contain the following sections, in this order.

1. **Title and objective:** your name, group, date, the task title, and the objective and problem statement in your own words.
2. **Environment:** CPU model, number of cores (`Runtime.availableProcessors()`), RAM, operating system, JDK version, and the exact command that starts the program.
3. **Design:**
   - a diagram of the pipeline (load → filter → save → report) that shows which pool runs which stage;
   - how the rows are split into strips, and why strips never write to the same pixel;
   - the pool sizes you chose and the reason for each.
4. **Source code** of all classes you wrote, as copyable text. Add comments at the key places: the strip boundaries, the `CompletableFuture` chain, the error handling, the timeout and the shutdown.
5. **Measurements** for every experiment:
   - a table with the median of at least 5 runs, the speed-up and a column "correct" (checksums match);
   - for Part 1, a graph of time against pool size and against the number of strips;
   - the warm-up policy you used, and the raw times of all runs in an appendix.
6. **Program output:** an excerpt of the progress lines of Part 2 (they must show that the order differs from the order of the ids), and the complete final report.
7. **Correctness evidence:** the comparison of checksums with the reference, and a statement that exactly images 3, 10 and 17 failed and image 5 timed out.
8. **Analysis**, one block per part:
   - what you observed, and why (Amdahl's law, task granularity, I/O-bound against CPU-bound work, pool size);
   - the comparison of strategies S1, S2 and S3;
   - any result that differs from what you expected, with your explanation.
9. **Part 3** (if done): an excerpt of the thread dump of the starvation deadlock, which thread waits for which task, and both fixes with an explanation of why each works.
10. **Answers to the discussion questions:** all 13 basic questions, and questions 14 and 15 if you did Part 3. Write each answer in your own words (2–5 sentences) and refer to your own measurements where they help.
11. **Conclusions:** what you learned, in 5–8 sentences, and the limitations of your experiments (synthetic images, simulated I/O, measurement noise).

### Formal requirements

- Submit one PDF file and the source code (an archive or a repository link) that compiles and runs with the command given in the report.
- Number and caption every table and graph, and refer to them in the text. Every number in the analysis must come from a table or a log in the report.
- Use monospaced font for code. Do not paste screenshots of text; paste the text itself.
- Write the objective, the analysis and the answers in your own words. Copied text is not accepted.
- Keep the report within 12 pages, not counting the code listings and the appendix of raw times.

## Grading

| Item | Points |
| --- | --- |
| Part 1: parallel filter, correct checksums, experiments with tables and explanation | 3 |
| Part 2: non-blocking pipeline, per-image error handling, timeout, ordered report, strategy comparison | 4 |
| Part 3 (extension): pool organization compared, starvation reproduced and fixed in two ways | 3 |
| **Total** | **10** |

Points are reduced if the results are correct only by chance, if blocking calls are used inside the stages, or if the report contains no explanation of the observed results.
