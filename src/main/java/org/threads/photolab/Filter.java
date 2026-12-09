package org.threads.photolab;

public interface Filter {

    void apply(int[] src, int[] dst, int width, int height, int fromRow, int toRow);
}
