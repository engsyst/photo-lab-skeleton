package org.threads.photolab;

import java.util.Set;

/** Result of processing one image (given). */
record ImageReport(int id, Status status, int checksum, long millis, Set<String> threads, String detail) {

    enum Status { OK, FAILED, TIMED_OUT }
}
