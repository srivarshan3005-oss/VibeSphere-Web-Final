package com.vibesphere.api.humanity;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HmAccessTest {
    private final HmRepositories.Members members = mock(HmRepositories.Members.class);
    private final HmAccess access = new HmAccess(members);

    private static HmSpace space(long id, long owner, String visibility) throws Exception {
        java.lang.reflect.Constructor<HmSpace> c = HmSpace.class.getDeclaredConstructor();
        c.setAccessible(true);
        HmSpace s = c.newInstance();
        s.id = id; s.ownerId = owner; s.visibility = visibility;
        return s;
    }

    @Test void ownerCanDoEverything() throws Exception {
        HmSpace s = space(1, 10, "PRIVATE");
        assertTrue(access.isOwner(s, 10L));
        assertTrue(access.canModerate(s, 10L));
    }

    @Test void strangerCannotSeePrivateOrSharedSpace() throws Exception {
        when(members.findBySpaceIdAndUserId(anyLong(), anyLong())).thenReturn(Optional.empty());
        assertFalse(access.canView(space(1, 10, "PRIVATE"), 99L));
        assertFalse(access.canView(space(1, 10, "SHARED"), 99L));
        assertFalse(access.canContribute(space(1, 10, "SHARED"), 99L));
    }

    @Test void publicSpaceIsOpenToSignedInUsersButNotModeration() throws Exception {
        when(members.findBySpaceIdAndUserId(anyLong(), anyLong())).thenReturn(Optional.empty());
        HmSpace s = space(1, 10, "PUBLIC");
        assertTrue(access.canView(s, 99L));
        assertTrue(access.canContribute(s, 99L));
        assertFalse(access.canModerate(s, 99L));
    }

    @Test void anonymousHasNoAccess() throws Exception {
        assertEquals(HmAccess.Level.NONE, access.levelFor(space(1, 10, "PUBLIC"), null));
    }

    @Test void moderatorModeratesMemberDoesNot() throws Exception {
        HmSpace s = space(1, 10, "PRIVATE");
        when(members.findBySpaceIdAndUserId(1L, 20L)).thenReturn(Optional.of(new HmMember(1L, 20L, "MODERATOR")));
        when(members.findBySpaceIdAndUserId(1L, 30L)).thenReturn(Optional.of(new HmMember(1L, 30L, "MEMBER")));
        assertTrue(access.canModerate(s, 20L));
        assertFalse(access.isOwner(s, 20L));
        assertTrue(access.canContribute(s, 30L));
        assertFalse(access.canModerate(s, 30L));
    }
}
