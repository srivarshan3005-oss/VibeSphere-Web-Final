package com.vibesphere.api.security;

import org.springframework.stereotype.Component;

import java.time.Duration;

/** Spring wrapper around {@link RateLimiter}; throws 429 when a key is over its limit. */
@Component
public class RateLimitService {
    private final RateLimiter limiter = new RateLimiter(System::currentTimeMillis);

    public void require(String key, int limit, Duration window) {
        RateLimiter.Decision d = limiter.tryAcquire(key, limit, window);
        if (!d.allowed()) throw new RateLimitExceededException(d.retryAfterSeconds());
    }

    public void reset(String key) { limiter.reset(key); }
}
