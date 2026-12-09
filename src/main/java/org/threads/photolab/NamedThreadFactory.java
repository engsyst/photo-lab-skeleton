package org.threads.photolab;

import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/** Creates threads named prefix-1, prefix-2, ... so that logs show who did what. */
class NamedThreadFactory implements ThreadFactory {
    private final String prefix;
    private final AtomicInteger counter = new AtomicInteger(1);

    NamedThreadFactory(String prefix) {
        this.prefix = prefix;
    }

    @Override
    public Thread newThread(Runnable task) {
        //  TODO (student): create a thread for 'task' named prefix-1, prefix-2, ...
        //  (use the counter above). The placeholder below creates an unnamed thread.
        return new Thread(task);
    }
}
