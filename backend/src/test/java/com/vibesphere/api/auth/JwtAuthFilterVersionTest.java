package com.vibesphere.api.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Truth table for token revocation: a bumped token_version must kill old tokens, including legacy ones. */
class JwtAuthFilterVersionTest {
    @Test void matchingVersionIsAccepted() { assertTrue(JwtAuthFilter.versionAccepted(2, 2, true)); }
    @Test void staleVersionIsRejected() { assertFalse(JwtAuthFilter.versionAccepted(1, 2, true)); }
    @Test void legacyTokenAcceptedOnlyWhileEnabledAndNeverRevoked() {
        assertTrue(JwtAuthFilter.versionAccepted(null, 0, true));
        assertFalse(JwtAuthFilter.versionAccepted(null, 0, false));
        assertFalse(JwtAuthFilter.versionAccepted(null, 1, true)); // after "log out everywhere"
    }
}
