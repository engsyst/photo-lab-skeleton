package org.threads.photolab;

/** Thrown by {@link ImageSource#load(int)} for a corrupted file (given). */
class CorruptedImageException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    CorruptedImageException(int id) {
        super("image " + id + " is corrupted");
    }
}
