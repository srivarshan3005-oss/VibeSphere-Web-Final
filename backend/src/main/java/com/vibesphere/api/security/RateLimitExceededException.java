package com.vibesphere.api.security;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** HTTP 429 carrying how long the caller should wait (sent as Retry-After). */
public class RateLimitExceededException extends ResponseStatusException {
    private final long retryAfterSeconds;

    public RateLimitExceededException(long retryAfterSeconds) {
        super(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts. Please wait and try again.");
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() { return retryAfterSeconds; }
}
