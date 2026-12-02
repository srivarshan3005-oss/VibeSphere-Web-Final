package com.vibesphere.api.earth;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MeRulesTest {
    // ---- mission status ----
    @Test void draftCanActivateOrCancelOnly() {
        assertTrue(MeRules.canTransition("DRAFT", "ACTIVE"));
        assertTrue(MeRules.canTransition("DRAFT", "CANCELLED"));
        assertFalse(MeRules.canTransition("DRAFT", "COMPLETED"));
        assertFalse(MeRules.canTransition("DRAFT", "PAUSED"));
    }
    @Test void activeAndPausedMoves() {
        assertTrue(MeRules.canTransition("ACTIVE", "PAUSED"));
        assertTrue(MeRules.canTransition("ACTIVE", "COMPLETED"));
        assertTrue(MeRules.canTransition("PAUSED", "ACTIVE"));
        assertFalse(MeRules.canTransition("PAUSED", "COMPLETED"));
    }
    @Test void finalStatesCannotChange() {
        for (String to : MeRules.MISSION_STATUSES) {
            assertFalse(MeRules.canTransition("COMPLETED", to), "COMPLETED -> " + to);
            assertFalse(MeRules.canTransition("CANCELLED", to), "CANCELLED -> " + to);
        }
    }
    @Test void unknownStatusHasNoTransitions() {
        assertFalse(MeRules.canTransition("BOGUS", "ACTIVE"));
        assertFalse(MeRules.canTransition(null, "ACTIVE"));
        assertFalse(MeRules.canTransition("DRAFT", null));
    }

    // ---- evidence urls ----
    @Test void evidenceUrlRules() {
        assertTrue(MeRules.isValidEvidenceUrl(null));
        assertTrue(MeRules.isValidEvidenceUrl(""));
        assertTrue(MeRules.isValidEvidenceUrl("https://example.org/report.pdf"));
        assertTrue(MeRules.isValidEvidenceUrl("/uploads/photo-1.png"));
        assertFalse(MeRules.isValidEvidenceUrl("http://example.org"));
        assertFalse(MeRules.isValidEvidenceUrl("javascript:alert(1)"));
        assertFalse(MeRules.isValidEvidenceUrl("https://"));
        assertFalse(MeRules.isValidEvidenceUrl("https://a b"));
        assertFalse(MeRules.isValidEvidenceUrl("/uploads/../etc/passwd"));
        assertFalse(MeRules.isValidEvidenceUrl("/uploads/.."));
        assertFalse(MeRules.isValidEvidenceUrl("/etc/passwd"));
        assertFalse(MeRules.isValidEvidenceUrl("https://" + "a".repeat(600)));
    }

    // ---- impact reports ----
    @Test void validImpactReportHasNoErrors() {
        assertTrue(MeRules.validateImpactReport("trees", new BigDecimal("120"), "count", "Counted by volunteers", false, null).isEmpty());
    }
    @Test void impactReportMissingFieldsAreAllReported() {
        List<String> e = MeRules.validateImpactReport(" ", null, "", null, false, null);
        assertEquals(4, e.size());
    }
    @Test void negativeValueRejected() {
        assertFalse(MeRules.validateImpactReport("t", new BigDecimal("-1"), "c", "x", false, null).isEmpty());
    }
    @Test void zeroValueAllowed() {
        assertTrue(MeRules.validateImpactReport("t", BigDecimal.ZERO, "c", "x", false, null).isEmpty());
    }
    @Test void estimateNeedsMethod() {
        assertFalse(MeRules.validateImpactReport("t", BigDecimal.ONE, "c", "x", true, " ").isEmpty());
        assertTrue(MeRules.validateImpactReport("t", BigDecimal.ONE, "c", "x", true, "Model X").isEmpty());
    }
    @Test void newImpactIsNeverVerified() {
        assertEquals("REPORTED", MeRules.initialImpactStatus(false));
        assertEquals("ESTIMATED", MeRules.initialImpactStatus(true));
    }

    // ---- verification ----
    @Test void reviewerCannotVerifyOwnReport() {
        assertEquals("an impact cannot be verified by the person who reported it",
                MeRules.verificationBlocker(5L, 5L, true, 2, "Site visit", "REPORTED").orElseThrow());
    }
    @Test void nonReviewerCannotVerify() {
        assertTrue(MeRules.verificationBlocker(5L, 6L, false, 2, "Site visit", "REPORTED").isPresent());
    }
    @Test void verificationNeedsEvidenceAndMethod() {
        assertTrue(MeRules.verificationBlocker(5L, 6L, true, 0, "Site visit", "REPORTED").isPresent());
        assertTrue(MeRules.verificationBlocker(5L, 6L, true, 1, " ", "REPORTED").isPresent());
        assertTrue(MeRules.verificationBlocker(5L, 6L, true, 1, null, "ESTIMATED").isPresent());
    }
    @Test void alreadyVerifiedCannotBeVerifiedAgain() {
        assertTrue(MeRules.verificationBlocker(5L, 6L, true, 1, "m", "VERIFIED").isPresent());
    }
    @Test void validVerificationIsAllowed() {
        assertTrue(MeRules.verificationBlocker(5L, 6L, true, 1, "Site visit 2026-05-01", "REPORTED").isEmpty());
        assertTrue(MeRules.verificationBlocker(5L, 6L, true, 3, "Lab test", "ESTIMATED").isEmpty());
    }
    @Test void nullReviewerRejected() {
        assertTrue(MeRules.verificationBlocker(5L, null, true, 1, "m", "REPORTED").isPresent());
    }
    @Test void removingLastEvidenceRevertsVerified() {
        assertEquals("REPORTED", MeRules.statusAfterEvidenceRemoval("VERIFIED", 0));
        assertEquals("VERIFIED", MeRules.statusAfterEvidenceRemoval("VERIFIED", 1));
        assertEquals("ESTIMATED", MeRules.statusAfterEvidenceRemoval("ESTIMATED", 0));
    }
    @Test void editingVerifiedFigureInvalidatesIt() {
        assertTrue(MeRules.editInvalidatesVerification("VERIFIED", true));
        assertFalse(MeRules.editInvalidatesVerification("VERIFIED", false));
        assertFalse(MeRules.editInvalidatesVerification("REPORTED", true));
    }

    // ---- labels and totals ----
    @Test void labelsNeverCallReportedVerified() {
        assertTrue(MeRules.statusLabel("REPORTED").contains("not independently verified"));
        assertTrue(MeRules.statusLabel("ESTIMATED").contains("not measured"));
        assertEquals("Verified by a reviewer", MeRules.statusLabel("VERIFIED"));
        assertTrue(MeRules.statusLabel("anything-else").contains("not independently verified"));
    }
    @Test void totalsKeepStatusesAndUnitsSeparate() {
        Map<String, BigDecimal> t = MeRules.totals(List.of(
                new MeRules.Figure("trees", "count", "REPORTED", new BigDecimal("100")),
                new MeRules.Figure("trees", "count", "REPORTED", new BigDecimal("20")),
                new MeRules.Figure("trees", "count", "VERIFIED", new BigDecimal("50")),
                new MeRules.Figure("trees", "count", "ESTIMATED", new BigDecimal("300")),
                new MeRules.Figure("trees", "ha", "REPORTED", new BigDecimal("2"))));
        assertEquals(4, t.size());
        assertEquals(new BigDecimal("120"), t.get("trees | count | REPORTED"));
        assertEquals(new BigDecimal("50"), t.get("trees | count | VERIFIED"));
        assertEquals(new BigDecimal("300"), t.get("trees | count | ESTIMATED"));
        assertEquals(new BigDecimal("2"), t.get("trees | ha | REPORTED"));
    }
    @Test void totalsOfNothingIsEmpty() { assertTrue(MeRules.totals(List.of()).isEmpty()); }

    // ---- milestones / progress ----
    @Test void overdueComesFromDatesOnly() {
        LocalDate today = LocalDate.of(2026, 12, 1);
        assertTrue(MeRules.isOverdue(LocalDate.of(2026, 11, 30), "PENDING", today));
        assertFalse(MeRules.isOverdue(LocalDate.of(2026, 12, 1), "PENDING", today));
        assertFalse(MeRules.isOverdue(LocalDate.of(2026, 11, 30), "DONE", today));
        assertFalse(MeRules.isOverdue(null, "PENDING", today));
    }
    @Test void progressHasNoPercentageWithoutMilestones() {
        assertFalse(MeRules.progress(0, 0).hasData());
        assertTrue(MeRules.progress(1, 3).hasData());
        assertEquals(33, MeRules.progress(1, 3).percent());
        assertEquals(100, MeRules.progress(4, 4).percent());
    }

    // ---- access model ----
    @Test void anonymousSeesNothing() { assertEquals(MeRules.Level.NONE, MeRules.levelFor(1L, null, null, "PUBLIC")); }
    @Test void ownerIsOwnerEvenOnPrivate() { assertEquals(MeRules.Level.OWNER, MeRules.levelFor(1L, 1L, null, "PRIVATE")); }
    @Test void publicStrangerIsReaderOnly() {
        MeRules.Level l = MeRules.levelFor(1L, 9L, null, "PUBLIC");
        assertEquals(MeRules.Level.READER, l);
        assertTrue(MeRules.canView(l)); assertTrue(MeRules.canDiscuss(l));
        assertFalse(MeRules.canContribute(l)); assertFalse(MeRules.canManage(l)); assertFalse(MeRules.canReview(l, false));
    }
    @Test void privateAndSharedHideFromStrangers() {
        assertEquals(MeRules.Level.NONE, MeRules.levelFor(1L, 9L, null, "PRIVATE"));
        assertEquals(MeRules.Level.NONE, MeRules.levelFor(1L, 9L, null, "SHARED"));
        assertFalse(MeRules.canView(MeRules.Level.NONE));
    }
    @Test void membersOfPrivateMissionAreRecognised() {
        assertEquals(MeRules.Level.MEMBER, MeRules.levelFor(1L, 9L, "MEMBER", "PRIVATE"));
        assertEquals(MeRules.Level.REVIEWER, MeRules.levelFor(1L, 9L, "REVIEWER", "SHARED"));
        assertEquals(MeRules.Level.COORDINATOR, MeRules.levelFor(1L, 9L, "COORDINATOR", "PRIVATE"));
        assertEquals(MeRules.Level.NONE, MeRules.levelFor(1L, 9L, "UNKNOWN_ROLE", "PRIVATE"));
    }
    @Test void contributionNeedsMembership() {
        assertTrue(MeRules.canContribute(MeRules.Level.MEMBER));
        assertTrue(MeRules.canContribute(MeRules.Level.REVIEWER));
        assertFalse(MeRules.canContribute(MeRules.Level.READER));
        assertFalse(MeRules.canContribute(MeRules.Level.NONE));
    }
    @Test void onlyCoordinatorAndOwnerManage() {
        assertTrue(MeRules.canManage(MeRules.Level.COORDINATOR));
        assertTrue(MeRules.canManage(MeRules.Level.OWNER));
        assertFalse(MeRules.canManage(MeRules.Level.REVIEWER));
        assertFalse(MeRules.canManage(MeRules.Level.MEMBER));
    }
    @Test void onlyOwnerManagesMembersAndDeletes() {
        for (MeRules.Level l : MeRules.Level.values()) {
            assertEquals(l == MeRules.Level.OWNER, MeRules.canManageMembers(l));
            assertEquals(l == MeRules.Level.OWNER, MeRules.canDelete(l));
        }
    }
    @Test void reviewIsForReviewersAndPlatformModeratorsNotOwners() {
        assertTrue(MeRules.canReview(MeRules.Level.REVIEWER, false));
        assertFalse(MeRules.canReview(MeRules.Level.OWNER, false));
        assertFalse(MeRules.canReview(MeRules.Level.COORDINATOR, false));
        assertTrue(MeRules.canReview(MeRules.Level.READER, true));
        assertFalse(MeRules.canReview(MeRules.Level.NONE, true));
    }
    @Test void visibilityAndRoleWhitelists() {
        assertTrue(MeRules.isValidVisibility("PUBLIC")); assertFalse(MeRules.isValidVisibility("WORLD")); assertFalse(MeRules.isValidVisibility(null));
        assertTrue(MeRules.isValidMemberRole("REVIEWER")); assertFalse(MeRules.isValidMemberRole("OWNER")); assertFalse(MeRules.isValidMemberRole(null));
    }

    // ---- helpers ----
    @Test void escapeLikeEscapesWildcards() { assertEquals("a\\%b\\_c\\\\", MeRules.escapeLike("a%b_c\\")); }
    @Test void blankToNull() {
        assertNull(MeRules.blankToNull("  "));
        assertNull(MeRules.blankToNull(null));
        assertEquals("x", MeRules.blankToNull(" x "));
    }
}
