package org.threads.photolab;

/**
 * Box blur (average of the (2r+1) x (2r+1) window, edge pixels are repeated) (given).
 * You may replace it with the filter from Practice 03.
 */
final class BoxBlurFilter implements Filter {
    private final int radius;

    BoxBlurFilter(int radius) {
        this.radius = radius;
    }

    @Override
    public void apply(int[] src, int[] dst, int width, int height, int fromRow, int toRow) {
        int count = (2 * radius + 1) * (2 * radius + 1);
        for (int y = fromRow; y < toRow; y++) {
            for (int x = 0; x < width; x++) {
                int r = 0, g = 0, b = 0;
                for (int dy = -radius; dy <= radius; dy++) {
                    int yy = Math.min(height - 1, Math.max(0, y + dy));
                    int row = yy * width;
                    for (int dx = -radius; dx <= radius; dx++) {
                        int xx = Math.min(width - 1, Math.max(0, x + dx));
                        int p = src[row + xx];
                        r += (p >> 16) & 0xFF;
                        g += (p >> 8) & 0xFF;
                        b += p & 0xFF;
                    }
                }
                dst[y * width + x] = 0xFF000000 | ((r / count) << 16) | ((g / count) << 8) | (b / count);
            }
        }
    }
}
