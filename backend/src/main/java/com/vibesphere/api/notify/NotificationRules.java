package com.vibesphere.api.notify;

import java.util.Set;

/** Pure rules for notifications: which event types exist and how they read. No titles or private details are ever included. */
public final class NotificationRules {
    private NotificationRules() {}

    public static final Set<String> TYPES = Set.of("ME_MEMBER_ADDED", "ME_JOINED", "ME_UPDATE_REPLY", "ME_IMPACT_REVIEWED",
            "ME_CONTENT_REMOVED", "HM_REPLY", "HM_DECISION");
    public static final Set<String> SCOPES = Set.of("ME_MISSION", "HM_SPACE", "WORLD", "SYSTEM");

    public static boolean isKnownType(String type) { return type != null && TYPES.contains(type); }
    public static boolean isKnownScope(String scope) { return scope != null && SCOPES.contains(scope); }

    /** Whether an event should create a notification at all: never for yourself, never without a recipient. */
    public static boolean shouldNotify(Long recipientId, Long actorId) { return recipientId != null && !recipientId.equals(actorId); }

    public static String text(String type, String actorUsername) {
        if (type == null) return "You have a new notification";
        String who = actorUsername == null || actorUsername.isBlank() ? "Someone" : "@" + actorUsername;
        return switch (type) {
            case "ME_MEMBER_ADDED" -> who + " added you to a mission";
            case "ME_JOINED" -> who + " joined your mission";
            case "ME_UPDATE_REPLY" -> who + " replied to your update";
            case "ME_IMPACT_REVIEWED" -> who + " reviewed an impact figure you reported";
            case "ME_CONTENT_REMOVED" -> "A coordinator or moderator hid something you posted";
            case "HM_REPLY" -> who + " replied to your entry";
            case "HM_DECISION" -> who + " decided a proposal you wrote";
            default -> "You have a new notification";
        };
    }

    /** In-app link for a scope, or null when there is none. Built from ids only. */
    public static String link(String scopeType, Long scopeId) {
        if (scopeId == null || scopeType == null) return null;
        return switch (scopeType) {
            case "ME_MISSION" -> "/earth/" + scopeId;
            case "HM_SPACE" -> "/humanity/" + scopeId;
            case "WORLD" -> "/worlds/" + scopeId;
            default -> null;
        };
    }
}
