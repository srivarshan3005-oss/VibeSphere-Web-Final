package com.vibesphere.api.notify;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NotificationRulesTest {
    @Test void knownTypesAndScopes() {
        assertTrue(NotificationRules.isKnownType("ME_JOINED"));
        assertTrue(NotificationRules.isKnownType("HM_REPLY"));
        assertFalse(NotificationRules.isKnownType("MADE_UP"));
        assertFalse(NotificationRules.isKnownType(null));
        assertTrue(NotificationRules.isKnownScope("ME_MISSION"));
        assertFalse(NotificationRules.isKnownScope("SECRET"));
    }
    @Test void neverNotifyYourselfOrNobody() {
        assertFalse(NotificationRules.shouldNotify(5L, 5L));
        assertFalse(NotificationRules.shouldNotify(null, 5L));
        assertTrue(NotificationRules.shouldNotify(5L, 6L));
        assertTrue(NotificationRules.shouldNotify(5L, null));
    }
    @Test void textNamesTheActorWithoutPrivateDetails() {
        assertEquals("@sam joined your mission", NotificationRules.text("ME_JOINED", "sam"));
        assertEquals("Someone joined your mission", NotificationRules.text("ME_JOINED", null));
        assertEquals("Someone joined your mission", NotificationRules.text("ME_JOINED", " "));
        assertEquals("@sam replied to your update", NotificationRules.text("ME_UPDATE_REPLY", "sam"));
        assertEquals("A coordinator or moderator hid something you posted", NotificationRules.text("ME_CONTENT_REMOVED", "sam"));
        assertEquals("You have a new notification", NotificationRules.text("UNKNOWN", "sam"));
    }
    @Test void everyTypeHasSpecificText() {
        for (String t : NotificationRules.TYPES) assertFalse(NotificationRules.text(t, "a").equals("You have a new notification"), t);
    }
    @Test void linksUseOnlyIds() {
        assertEquals("/earth/5", NotificationRules.link("ME_MISSION", 5L));
        assertEquals("/humanity/3", NotificationRules.link("HM_SPACE", 3L));
        assertEquals("/worlds/2", NotificationRules.link("WORLD", 2L));
        assertNull(NotificationRules.link("SYSTEM", 1L));
        assertNull(NotificationRules.link("ME_MISSION", null));
    }
}
