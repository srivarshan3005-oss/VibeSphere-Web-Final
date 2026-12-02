package com.vibesphere.api.life;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;

/** Pure helper logic for Life Branch (no Spring, no database) so it is easy to unit test. */
public final class LifeRules {
    private LifeRules() {}

    public static int clampProgress(Integer p) { return p == null ? 0 : Math.max(0, Math.min(100, p)); }

    /** Average progress of goals; DROPPED goals are ignored, ACHIEVED count as 100. Empty gives 0. */
    public static int averageProgress(Collection<LifeGoal> goals) {
        int sum = 0, n = 0;
        for (LifeGoal g : goals) {
            if ("DROPPED".equals(g.status)) continue;
            sum += "ACHIEVED".equals(g.status) ? 100 : clampProgress(g.progress);
            n++;
        }
        return n == 0 ? 0 : Math.round((float) sum / n);
    }

    /**
     * Consecutive days with a check-in, counted back from today. If today has none yet the streak is still alive
     * when yesterday has one (the day is not over).
     */
    public static int currentStreak(Set<LocalDate> days, LocalDate today) {
        LocalDate cursor = days.contains(today) ? today : today.minusDays(1);
        int streak = 0;
        while (days.contains(cursor)) { streak++; cursor = cursor.minusDays(1); }
        return streak;
    }

    /** Attachment must be an uploaded file path or an https URL; no scripts, no whitespace. */
    public static boolean isSafeAttachment(String url) {
        if (url == null || url.isBlank()) return true;
        if (url.length() > 2048 || url.chars().anyMatch(Character::isWhitespace)) return false;
        return url.startsWith("/uploads/") || url.startsWith("https://");
    }

    /** Escapes LIKE wildcards so user text is matched literally (queries use escape '\'). */
    public static String escapeLike(String q) {
        return q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    public static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
