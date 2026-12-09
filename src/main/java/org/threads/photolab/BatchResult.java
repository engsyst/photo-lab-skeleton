package org.threads.photolab;

import java.util.List;

/** Reports of all images (in id order) and the total time of the batch (given). */
record BatchResult(List<ImageReport> reports, long totalMs) {
}
