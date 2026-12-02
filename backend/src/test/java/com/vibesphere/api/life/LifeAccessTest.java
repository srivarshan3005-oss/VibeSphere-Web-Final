package com.vibesphere.api.life;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LifeAccessTest {
    private final LifeRepositories.Members members = mock(LifeRepositories.Members.class);
    private final LifeAccess access = new LifeAccess(members);

    private static LifeJourney journey(long id, long owner, String visibility) throws Exception {
        java.lang.reflect.Constructor<LifeJourney> c = LifeJourney.class.getDeclaredConstructor();
        c.setAccessible(true);
        LifeJourney j = c.newInstance();
        j.id = id; j.ownerId = owner; j.visibility = visibility;
        return j;
    }

    @Test void ownerHasFullControl() throws Exception {
        LifeJourney j = journey(1, 10, "PRIVATE");
        assertEquals(LifeAccess.Level.OWNER, access.levelFor(j, 10L));
        assertTrue(access.isOwner(j, 10L));
    }

    @Test void strangerCannotSeePrivateOrSharedJourney() throws Exception {
        when(members.findByJourneyIdAndUserId(anyLong(), anyLong())).thenReturn(Optional.empty());
        assertFalse(access.canView(journey(1, 10, "PRIVATE"), 99L));
        assertFalse(access.canView(journey(1, 10, "SHARED"), 99L));
    }

    @Test void anonymousHasNoAccessEvenToPublic() throws Exception {
        assertEquals(LifeAccess.Level.NONE, access.levelFor(journey(1, 10, "PUBLIC"), null));
    }

    @Test void publicJourneyIsReadOnlyForSignedInStrangers() throws Exception {
        when(members.findByJourneyIdAndUserId(anyLong(), anyLong())).thenReturn(Optional.empty());
        LifeJourney j = journey(1, 10, "PUBLIC");
        assertTrue(access.canView(j, 99L));
        assertFalse(access.canEdit(j, 99L));
    }

    @Test void memberRolesMapToEditAndView() throws Exception {
        LifeJourney j = journey(1, 10, "PRIVATE");
        when(members.findByJourneyIdAndUserId(1L, 20L)).thenReturn(Optional.of(new LifeMember(1L, 20L, "EDITOR")));
        when(members.findByJourneyIdAndUserId(1L, 30L)).thenReturn(Optional.of(new LifeMember(1L, 30L, "VIEWER")));
        assertTrue(access.canEdit(j, 20L));
        assertFalse(access.isOwner(j, 20L));
        assertTrue(access.canView(j, 30L));
        assertFalse(access.canEdit(j, 30L));
    }
}
