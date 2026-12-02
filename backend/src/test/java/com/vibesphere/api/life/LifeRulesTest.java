package com.vibesphere.api.life;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class LifeRulesTest {
    private static LifeGoal goal(String status, int progress) throws Exception {
        java.lang.reflect.Constructor<LifeGoal> c = LifeGoal.class.getDeclaredConstructor();
        c.setAccessible(true);
        LifeGoal g = c.newInstance();
        g.status = status; g.progress = progress;
        return g;
    }

    @Test void clampProgressKeepsRange() {
        assertEquals(0, LifeRules.clampProgress(null));
        assertEquals(0, LifeRules.clampProgress(-5));
        assertEquals(100, LifeRules.clampProgress(250));
        assertEquals(42, LifeRules.clampProgress(42));
    }

    @Test void averageIgnoresDroppedAndCountsAchievedAs100() throws Exception {
        assertEquals(0, LifeRules.averageProgress(List.of()));
        assertEquals(0, LifeRules.averageProgress(List.of(goal("DROPPED", 90))));
        assertEquals(75, LifeRules.averageProgress(List.of(goal("OPEN", 50), goal("ACHIEVED", 0), goal("DROPPED", 10))));
    }

    @Test void streakCountsBackFromTodayOrYesterday() {
        LocalDate today = LocalDate.of(2026, 12, 1);
        assertEquals(0, LifeRules.currentStreak(Set.of(), today));
        assertEquals(3, LifeRules.currentStreak(Set.of(today, today.minusDays(1), today.minusDays(2)), today));
        assertEquals(2, LifeRules.currentStreak(Set.of(today.minusDays(1), today.minusDays(2)), today), "today not over yet");
        assertEquals(0, LifeRules.currentStreak(Set.of(today.minusDays(2)), today), "gap breaks the streak");
        assertEquals(1, LifeRules.currentStreak(Set.of(today, today.minusDays(2)), today));
    }

    @Test void attachmentMustBeUploadOrHttps() {
        assertTrue(LifeRules.isSafeAttachment(null));
        assertTrue(LifeRules.isSafeAttachment(""));
        assertTrue(LifeRules.isSafeAttachment("/uploads/abc.png"));
        assertTrue(LifeRules.isSafeAttachment("https://example.org/a.pdf"));
        assertFalse(LifeRules.isSafeAttachment("javascript:alert(1)"));
        assertFalse(LifeRules.isSafeAttachment("http://example.org/a"));
        assertFalse(LifeRules.isSafeAttachment("https://example.org/a b"));
        assertFalse(LifeRules.isSafeAttachment("data:text/html,x"));
    }

    @Test void likeWildcardsAreEscaped() {
        assertEquals("100\\%", LifeRules.escapeLike("100%"));
        assertEquals("a\\_b", LifeRules.escapeLike("a_b"));
        assertEquals("a\\\\b", LifeRules.escapeLike("a\\b"));
    }
}
