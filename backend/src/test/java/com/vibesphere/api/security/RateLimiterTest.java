package com.vibesphere.api.security;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class RateLimiterTest {
    private final AtomicLong now = new AtomicLong(1_000_000);
    private final RateLimiter limiter = new RateLimiter(now::get);
    private static final Duration TEN_MIN = Duration.ofMinutes(10);

    @Test void allowsUpToTheLimitThenBlocks() {
        for (int i = 0; i < 5; i++) assertTrue(limiter.tryAcquire("k", 5, TEN_MIN).allowed());
        RateLimiter.Decision d = limiter.tryAcquire("k", 5, TEN_MIN);
        assertFalse(d.allowed());
        assertEquals(600, d.retryAfterSeconds());
    }

    @Test void retryAfterShrinksAsTimePasses() {
        for (int i = 0; i < 2; i++) limiter.tryAcquire("k", 2, TEN_MIN);
        now.addAndGet(Duration.ofMinutes(4).toMillis());
        assertEquals(360, limiter.tryAcquire("k", 2, TEN_MIN).retryAfterSeconds());
    }

    @Test void windowExpiryResetsTheCounter() {
        for (int i = 0; i < 3; i++) limiter.tryAcquire("k", 3, TEN_MIN);
        assertFalse(limiter.tryAcquire("k", 3, TEN_MIN).allowed());
        now.addAndGet(TEN_MIN.toMillis());
        assertTrue(limiter.tryAcquire("k", 3, TEN_MIN).allowed());
    }

    @Test void keysAreIndependent() {
        for (int i = 0; i < 3; i++) limiter.tryAcquire("a", 3, TEN_MIN);
        assertFalse(limiter.tryAcquire("a", 3, TEN_MIN).allowed());
        assertTrue(limiter.tryAcquire("b", 3, TEN_MIN).allowed());
    }

    @Test void resetClearsAKey() {
        for (int i = 0; i < 3; i++) limiter.tryAcquire("a", 3, TEN_MIN);
        limiter.reset("a");
        assertTrue(limiter.tryAcquire("a", 3, TEN_MIN).allowed());
    }

    @Test void memoryIsBounded() {
        for (int i = 0; i < RateLimiter.MAX_KEYS + 500; i++) limiter.tryAcquire("k" + i, 1, TEN_MIN);
        assertTrue(limiter.size() <= RateLimiter.MAX_KEYS);
    }
}
