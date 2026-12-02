package com.vibesphere.api.notify;

/**
 * Each product area says whether a user may still see the resource a notification points at. Checked on every read, so a
 * notification about a resource that became private, was deleted, or whose member was removed is never shown.
 */
public interface NotificationScopeAccess {
    boolean supports(String scopeType);
    boolean canView(String scopeType, Long scopeId, Long userId);
}
