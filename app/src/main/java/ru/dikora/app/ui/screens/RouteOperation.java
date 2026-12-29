package ru.dikora.app.ui.screens;

import java.util.concurrent.CancellationException;
import java.util.concurrent.Executor;

// Single use. Never run provider code while holding this monitor.
final class RouteOperation {
    final String key = "route-" + java.util.UUID.randomUUID();
    private static final java.util.concurrent.Semaphore PROVIDER = new java.util.concurrent.Semaphore(1);
    private static final java.util.concurrent.Semaphore CLEANUP = new java.util.concurrent.Semaphore(1);

    static boolean enterProvider() { return PROVIDER.tryAcquire(); }
    static void leaveProvider() { PROVIDER.release(); }

    private boolean pending = true;
    private Runnable cleanup;

    boolean cancel(Executor io) {
        Runnable action;
        synchronized (this) {
            if (!pending) return false;
            pending = false;
            action = cleanup;
            cleanup = null;
        }
        // A stuck close must not accumulate cleanup jobs or block the UI.
        if (action != null && CLEANUP.tryAcquire()) {
            // Some executors reject the job synchronously. Release the slot
            // only if the cleanup did not start; an inline executor already
            // releases it in the runnable's finally block.
            java.util.concurrent.atomic.AtomicBoolean started = new java.util.concurrent.atomic.AtomicBoolean(false);
            try {
                io.execute(() -> {
                    started.set(true);
                    try { action.run(); } finally { CLEANUP.release(); }
                });
            } catch (RuntimeException rejected) {
                if (!started.get()) CLEANUP.release();
            }
        }
        return true;
    }

    synchronized void claimWrite() {
        checkReading();
        pending = false;
    }

    synchronized void checkReading() {
        if (!pending) throw new CancellationException();
    }

    synchronized void onCancel(Runnable action) {
        checkReading();
        cleanup = action;
    }

    synchronized void release() {
        cleanup = null;
    }
}
