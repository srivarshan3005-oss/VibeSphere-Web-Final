package com.vibesphere.api.earth;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/**
 * Pure rules for Mission Earth (no Spring, no database). Keeps the integrity rules testable:
 * reported, estimated and verified impact are different things and are never merged or relabelled.
 */
public final class MeRules {
    private MeRules() {}

    public static final Set<String> MISSION_STATUSES = Set.of("DRAFT", "ACTIVE", "PAUSED", "COMPLETED", "CANCELLED");
    public static final Set<String> IMPACT_STATUSES = Set.of("REPORTED", "ESTIMATED", "VERIFIED");

    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
            "DRAFT", Set.of("ACTIVE", "CANCELLED"),
            "ACTIVE", Set.of("PAUSED", "COMPLETED", "CANCELLED"),
            "PAUSED", Set.of("ACTIVE", "CANCELLED"),
            "COMPLETED", Set.of(),
            "CANCELLED", Set.of());

    /** Allowed mission status changes. Completed and cancelled missions are final. */
    public static boolean canTransition(String from, String to) {
        if (from == null || to == null) return false;
        return TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    /** Same pattern the database enforces: https link, or a stored upload path. */
    public static boolean isValidEvidenceUrl(String url) {
        if (url == null || url.isBlank()) return true;
        if (url.length() > 500 || url.chars().anyMatch(Character::isWhitespace)) return false;
        if (url.startsWith("https://")) return url.length() > "https://".length();
        return url.matches("/uploads/[A-Za-z0-9._-]+") && !url.equals("/uploads/..") && !url.equals("/uploads/.");
    }

    /** Result of validating a new impact report. Empty list = valid. */
    public static List<String> validateImpactReport(String category, BigDecimal value, String unit, String explanation,
                                                    boolean estimated, String method) {
        List<String> errs = new ArrayList<>();
        if (category == null || category.isBlank()) errs.add("category is required");
        if (value == null) errs.add("value is required");
        else if (value.signum() < 0) errs.add("value must not be negative");
        if (unit == null || unit.isBlank()) errs.add("unit is required");
        if (explanation == null || explanation.isBlank()) errs.add("explanation is required");
        if (estimated && (method == null || method.isBlank())) errs.add("an estimate must state its method");
        return errs;
    }

    /** New impact reports are REPORTED, or ESTIMATED when the author says it is a model/estimate. Never VERIFIED at creation. */
    public static String initialImpactStatus(boolean estimated) { return estimated ? "ESTIMATED" : "REPORTED"; }

    /**
     * Whether a reviewer may mark an impact VERIFIED. Returns an empty Optional when allowed, otherwise the reason.
     * Reviewer must hold a review role, must not be the reporter, and the impact needs a method and at least one evidence item.
     */
    public static Optional<String> verificationBlocker(Long reportedBy, Long reviewerId, boolean reviewerHasReviewRole,
                                                       int evidenceCount, String method, String currentStatus) {
        if (reviewerId == null) return Optional.of("reviewer required");
        if (!reviewerHasReviewRole) return Optional.of("only a reviewer of this mission can verify");
        if (Objects.equals(reportedBy, reviewerId)) return Optional.of("an impact cannot be verified by the person who reported it");
        if ("VERIFIED".equals(currentStatus)) return Optional.of("already verified");
        if (evidenceCount < 1) return Optional.of("at least one evidence item is required");
        if (method == null || method.isBlank()) return Optional.of("the verification method must be written down");
        return Optional.empty();
    }

    /** If evidence is removed and none remains, a verified figure goes back to REPORTED (and the review history records it). */
    public static String statusAfterEvidenceRemoval(String status, int remainingEvidence) {
        return "VERIFIED".equals(status) && remainingEvidence < 1 ? "REPORTED" : status;
    }

    /** Editing the number, unit or method of a verified figure invalidates the verification. */
    public static boolean editInvalidatesVerification(String status, boolean materialFieldChanged) {
        return "VERIFIED".equals(status) && materialFieldChanged;
    }

    /** Plain wording the UI must show next to a figure. */
    public static String statusLabel(String status) {
        return switch (status) {
            case "VERIFIED" -> "Verified by a reviewer";
            case "ESTIMATED" -> "Estimate (not measured)";
            default -> "Reported (not independently verified)";
        };
    }

    /** One impact figure for totalling. */
    public record Figure(String category, String unit, String status, BigDecimal value) {}

    /**
     * Totals per (category, unit, status). REPORTED, ESTIMATED and VERIFIED are never added together, and different
     * units are never added together.
     */
    public static Map<String, BigDecimal> totals(List<Figure> figures) {
        Map<String, BigDecimal> out = new TreeMap<>();
        for (Figure f : figures) out.merge(f.category() + " | " + f.unit() + " | " + f.status(), f.value(), BigDecimal::add);
        return out;
    }

    /** Overdue is derived from dates only. */
    public static boolean isOverdue(LocalDate due, String status, LocalDate today) {
        return due != null && !"DONE".equals(status) && due.isBefore(today);
    }

    /** Progress is completed/total milestones; with none there is no percentage. */
    public record Progress(int done, int total) {
        public boolean hasData() { return total > 0; }
        public int percent() { return total == 0 ? 0 : (int) Math.round(100.0 * done / total); }
    }

    public static Progress progress(int done, int total) { return new Progress(done, total); }

    // ---------- access model ----------
    /**
     * NONE: cannot see it (callers answer 404). READER: signed-in user on a PUBLIC mission (read + discuss).
     * MEMBER: contribute evidence and impact reports. REVIEWER: member who may verify others' impact figures.
     * COORDINATOR: manage mission, milestones and updates. OWNER: everything incl. members, reviewers and delete.
     */
    public enum Level { NONE, READER, MEMBER, REVIEWER, COORDINATOR, OWNER }

    public static Level levelFor(Long ownerId, Long userId, String memberRole, String visibility) {
        if (userId == null) return Level.NONE;
        if (userId.equals(ownerId)) return Level.OWNER;
        if (memberRole != null) {
            switch (memberRole) {
                case "COORDINATOR": return Level.COORDINATOR;
                case "REVIEWER": return Level.REVIEWER;
                case "MEMBER": return Level.MEMBER;
                default: break;
            }
        }
        return "PUBLIC".equals(visibility) ? Level.READER : Level.NONE;
    }

    public static boolean canView(Level l) { return l != Level.NONE; }
    public static boolean canDiscuss(Level l) { return l != Level.NONE; }
    public static boolean canContribute(Level l) { return l == Level.MEMBER || l == Level.REVIEWER || l == Level.COORDINATOR || l == Level.OWNER; }
    public static boolean canManage(Level l) { return l == Level.COORDINATOR || l == Level.OWNER; }
    public static boolean canManageMembers(Level l) { return l == Level.OWNER; }
    public static boolean canDelete(Level l) { return l == Level.OWNER; }
    /** Mission reviewers and platform moderators/admins may review impact figures; ordinary owners and coordinators may not. */
    public static boolean canReview(Level l, boolean platformModerator) { return l == Level.REVIEWER || (platformModerator && l != Level.NONE); }
    /** Visibility is restricted to its known values. */
    public static boolean isValidVisibility(String v) { return "PRIVATE".equals(v) || "SHARED".equals(v) || "PUBLIC".equals(v); }
    public static boolean isValidMemberRole(String r) { return "MEMBER".equals(r) || "COORDINATOR".equals(r) || "REVIEWER".equals(r); }

    public static String escapeLike(String q) { return q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_"); }
    public static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
