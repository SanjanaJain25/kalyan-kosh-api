package com.example.kalyan_kosh_api.security;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.TimeUnit;

/**
 * Thread-safe sliding one-minute request budget. A zero result admits the
 * request; a positive result is the minimum Retry-After duration in seconds.
 */
final class SlidingRequestWindow {
    private static final long WINDOW_NANOS = TimeUnit.MINUTES.toNanos(1);
    private final Deque<Long> accepted = new ArrayDeque<>();

    synchronized int acquire(int limit) {
        return acquireAt(limit, System.nanoTime());
    }

    synchronized int acquireAt(int limit, long now) {
        while (!accepted.isEmpty() && now - accepted.peekFirst() >= WINDOW_NANOS) {
            accepted.removeFirst();
        }
        if (accepted.size() >= limit) {
            long remaining = WINDOW_NANOS - (now - accepted.peekFirst());
            return (int) Math.max(1, (remaining + TimeUnit.SECONDS.toNanos(1) - 1)
                    / TimeUnit.SECONDS.toNanos(1));
        }
        accepted.addLast(now);
        return 0;
    }
}
