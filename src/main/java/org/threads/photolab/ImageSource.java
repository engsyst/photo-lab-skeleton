package org.threads.photolab;

import java.util.Random;

/**
 * Simulated disk (given). Images are synthetic and depend only on the id.
 * <ul>
 *   <li>load: sleeps 100-200 ms; image 5 sleeps 5000 ms; ids with id % 7 == 3 are corrupted;</li>
 *   <li>save: sleeps 50-100 ms.</li>
 * </ul>
 */
final class ImageSource {
    static final int SLOW_ID = 5;
    static final long SLOW_LOAD_MS = 5000;

    private final int width;
    private final int height;

    ImageSource(int width, int height) {
        this.width = width;
        this.height = height;
    }

    int width()  { return width; }
    int height() { return height; }

    static boolean isCorrupted(int id) { return id % 7 == 3; }
    static boolean isSlow(int id)      { return id == SLOW_ID; }

    /** Creates the image without any delay (used for the reference results and for Part 1). */
    ImageData generate(int id) {
        ImageData img = new ImageData(width, height);
        int seed = id * 0x9E3779B1 + 12345;
        for (int i = 0; i < img.pixels.length; i++) {
            seed = seed * 1664525 + 1013904223;
            img.pixels[i] = 0xFF000000 | (seed >>> 8);
        }
        return img;
    }

    /** Simulates reading a file from a slow disk. */
    ImageData load(int id) {
        sleep(isSlow(id) ? SLOW_LOAD_MS : 100 + new Random(id).nextInt(101));
        if (isCorrupted(id)) throw new CorruptedImageException(id);
        return generate(id);
    }

    /** Simulates writing a file to a slow disk. */
    void save(int id, ImageData image) {
        sleep(50 + new Random(id * 31L).nextInt(51));
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while doing I/O", e);
        }
    }
}
