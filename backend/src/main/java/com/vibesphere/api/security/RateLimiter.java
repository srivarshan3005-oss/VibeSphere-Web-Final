package com.vibesphere.api.security;

import java.time.Duration;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Fixed-window in-memory limiter, keyed by an arbitrary string (e.g. "login:1.2.3.4").
 *
 * Limits: state is per JVM (fine for one container, not shared across replicas) and a fixed window allows up to
 * 2x the limit across a window boundary. Memory is bounded by {@link #MAX_KEYS}.
 */
public final class RateLimiter {
    public record Decision(boolean allowed, long retryAfterSeconds) {}

    static final int MAX_KEYS = 10_000;

    private static final class Window {
        final long start;
        final long lengthMs;
        int count;
        Window(long start, long lengthMs) { this.start = start; this.lengthMs = lengthMs; }
    }

    private final LongSupplier clockMillis;
    private final Map<String, Window> windows = new HashMap<>();

    public RateLimiter(LongSupplier clockMillis) { this.clockMillis = clockMillis; }

    public synchronized Decision tryAcquire(String key, int limit, Duration window) {
        long now = clockMillis.getAsLong();
        long lengthMs = window.toMillis();
        Window w = windows.get(key);
        if (w == null || now - w.start >= w.lengthMs) {
            if (windows.size() >= MAX_KEYS) evict(now);
            w = new Window(now, lengthMs);
            windows.put(key, w);
        }
        if (w.count >= limit) {
            long remainingMs = w.start + w.lengthMs - now;
            return new Decision(false, Math.max(1, (remainingMs + 999) / 1000));
        }
        w.count++;
        return new Decision(true, 0);
    }

    /** Forget a key (e.g. after a successful login clears the failed-attempt counter). */
    public synchronized void reset(String key) { windows.remove(key); }

    private void evict(long now) {
        Iterator<Map.Entry<String, Window>> it = windows.entrySet().iterator();
        while (it.hasNext()) {
            Window w = it.next().getValue();
            if (now - w.start >= w.lengthMs) it.remove();
        }
        if (windows.size() >= MAX_KEYS) { // still full of live windows: drop an arbitrary tenth rather than refuse service
            int drop = MAX_KEYS / 10;
            it = windows.entrySet().iterator();
            while (it.hasNext() && drop-- > 0) { it.next(); it.remove(); }
        }
    }

    synchronized int size() { return windows.size(); }
}
