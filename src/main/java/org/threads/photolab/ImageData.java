package org.threads.photolab;

import java.util.Arrays;

/** A raster image: packed 0xAARRGGBB pixels, row after row (given). */
final class ImageData {
    final int width;
    final int height;
    final int[] pixels;

    ImageData(int width, int height) {
        this.width = width;
        this.height = height;
        this.pixels = new int[width * height];
    }

    /** Checksum used to compare parallel results with the single-threaded reference. */
    int checksum() {
        return Arrays.hashCode(pixels);
    }
}
