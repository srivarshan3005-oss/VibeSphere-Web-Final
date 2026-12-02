package com.vibesphere.api.security;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TokenHasherTest {
    @Test void tokensAreLongUrlSafeAndUnique() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            String t = TokenHasher.newToken();
            assertEquals(43, t.length());
            assertTrue(t.matches("[A-Za-z0-9_-]+"));
            assertTrue(seen.add(t));
        }
    }

    @Test void hashIsStable64HexAndKnownVector() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", TokenHasher.sha256Hex("abc"));
        assertEquals(64, TokenHasher.sha256Hex(TokenHasher.newToken()).length());
    }

    @Test void differentTokensHaveDifferentHashes() {
        assertNotEquals(TokenHasher.sha256Hex("a"), TokenHasher.sha256Hex("b"));
    }
}
