package org.threads.photolab;

import java.util.concurrent.Executor;

/** Everything one image pipeline needs (given). */
record Config(ImageSource source, Filter filter, Executor io, Executor compute, int strips, long timeoutMs) {
}
