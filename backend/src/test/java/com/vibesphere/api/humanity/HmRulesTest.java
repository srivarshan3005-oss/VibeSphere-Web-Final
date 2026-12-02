package com.vibesphere.api.humanity;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HmRulesTest {
    @Test void onlyIdeasAndProposalsAreVotable() {
        assertTrue(HmRules.isVotable("IDEA"));
        assertTrue(HmRules.isVotable("PROPOSAL"));
        assertFalse(HmRules.isVotable("DISCUSSION"));
        assertFalse(HmRules.isVotable("CONTRIBUTION"));
    }

    @Test void votingTogglesAndReplaces() {
        assertEquals(1, HmRules.nextVote(0, 1));
        assertEquals(0, HmRules.nextVote(1, 1), "same vote again removes it");
        assertEquals(-1, HmRules.nextVote(1, -1), "different vote replaces");
        assertEquals(0, HmRules.nextVote(-1, 0));
    }

    @Test void sourceUrlMustBeHttpsOrEmpty() {
        assertTrue(HmRules.isValidSourceUrl(null));
        assertTrue(HmRules.isValidSourceUrl(""));
        assertTrue(HmRules.isValidSourceUrl("https://example.org/paper"));
        assertFalse(HmRules.isValidSourceUrl("http://example.org"));
        assertFalse(HmRules.isValidSourceUrl("javascript:alert(1)"));
        assertFalse(HmRules.isValidSourceUrl("https://example.org/a b"));
    }

    @Test void onlyProposalsHaveADecision() {
        assertTrue(HmRules.isValidStatusFor("PROPOSAL", "ACCEPTED"));
        assertTrue(HmRules.isValidStatusFor("IDEA", "OPEN"));
        assertFalse(HmRules.isValidStatusFor("IDEA", "ACCEPTED"));
        assertFalse(HmRules.isValidStatusFor("DISCUSSION", "REJECTED"));
    }

    @Test void summaryOnlyCountsAndListsExistingEntries() {
        HmDtos.GeneratedSummary s = HmRules.summarize(List.of(
                new HmRules.Scored("IDEA", "Solar roofs", "OPEN", 5),
                new HmRules.Scored("IDEA", "Bike lanes", "OPEN", 9),
                new HmRules.Scored("PROPOSAL", "Open data portal", "OPEN", 2),
                new HmRules.Scored("PROPOSAL", "Done thing", "ACCEPTED", 1),
                new HmRules.Scored("DISCUSSION", "Chat", "OPEN", 0)));
        assertTrue(s.generated());
        assertEquals("built-in-extractive", s.provider());
        assertEquals(5, s.totalEntries());
        assertEquals(2, s.byKind().get("IDEA"));
        assertEquals("Bike lanes (score 9)", s.topEntries().get(0));
        assertFalse(s.topEntries().stream().anyMatch(t -> t.startsWith("Chat")), "discussions are not ranked");
        assertEquals(List.of("Open data portal"), s.openProposals());
    }

    @Test void summaryOfNothingIsEmptyNotInvented() {
        HmDtos.GeneratedSummary s = HmRules.summarize(List.of());
        assertEquals(0, s.totalEntries());
        assertTrue(s.topEntries().isEmpty());
        assertTrue(s.openProposals().isEmpty());
    }

    @Test void likeWildcardsAreEscaped() {
        assertEquals("50\\%", HmRules.escapeLike("50%"));
        assertEquals("a\\_b", HmRules.escapeLike("a_b"));
    }
}
