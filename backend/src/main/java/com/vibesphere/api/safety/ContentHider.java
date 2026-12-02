package com.vibesphere.api.safety;

/**
 * Extension point so each product area decides how reported content is removed. ModerationService handles POST and
 * COMMENT itself and asks every ContentHider for other target types (HM_ENTRY, HM_COMMENT, ME_UPDATE, ME_MISSION, ...).
 * Content is hidden, not erased, so history and audit stay intact.
 */
public interface ContentHider {
    /** True when this hider handles the reported target type. */
    boolean supports(String targetType);

    /** Hides the target. Must throw ResponseStatusException(CONFLICT) if the target no longer exists. */
    void hide(String targetType, Long targetId, Long moderatorId);
}
