package com.vibesphere.api.worlds;

import com.vibesphere.api.user.AppUser;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WorldAccessTest {
    private final WorldMemberRepository members = mock(WorldMemberRepository.class);
    private final WorldAccess access = new WorldAccess(members);

    private static AppUser user(long id) {
        AppUser u = mock(AppUser.class);
        when(u.getId()).thenReturn(id);
        return u;
    }

    private static World world(long id, String visibility, AppUser owner) {
        World w = mock(World.class);
        when(w.getId()).thenReturn(id);
        when(w.getVisibility()).thenReturn(visibility);
        when(w.getOwner()).thenReturn(owner);
        return w;
    }

    private void memberRole(long worldId, long userId, String role) {
        WorldMember m = new WorldMember(worldId, userId, role);
        when(members.findByWorldIdAndUserId(worldId, userId)).thenReturn(Optional.of(m));
    }

    @Test void ownerHasFullAccessIncludingOwnerOnlyActions() {
        AppUser owner = user(1);
        World w = world(10, "PRIVATE", owner);
        assertEquals(WorldAccess.Level.OWNER, access.levelFor(w, owner));
        assertTrue(access.canEdit(w, owner));
        assertTrue(access.isOwner(w, owner));
    }

    @Test void editorCanEditButIsNotOwner() {
        World w = world(10, "PRIVATE", user(1));
        AppUser editor = user(2);
        memberRole(10, 2, "EDITOR");
        assertTrue(access.canEdit(w, editor));
        assertFalse(access.isOwner(w, editor));
    }

    @Test void viewerCanReadButCannotEdit() {
        World w = world(10, "PRIVATE", user(1));
        AppUser viewer = user(3);
        memberRole(10, 3, "VIEWER");
        assertTrue(access.canView(w, viewer));
        assertFalse(access.canEdit(w, viewer));
    }

    @Test void publicWorldIsReadableByAnySignedInUserButNotEditable() {
        World w = world(10, "PUBLIC", user(1));
        when(members.findByWorldIdAndUserId(10L, 5L)).thenReturn(Optional.empty());
        AppUser stranger = user(5);
        assertTrue(access.canView(w, stranger));
        assertFalse(access.canEdit(w, stranger));
    }

    @Test void privateWorldIsHiddenFromStrangers() {
        World w = world(10, "PRIVATE", user(1));
        when(members.findByWorldIdAndUserId(10L, 5L)).thenReturn(Optional.empty());
        assertFalse(access.canView(w, user(5)));
    }

    @Test void anonymousViewerSeesNothingEvenOfPublicWorlds() {
        World w = world(10, "PUBLIC", user(1));
        assertFalse(access.canView(w, null));
        assertEquals(WorldAccess.Level.NONE, access.levelFor(w, null));
    }

    @Test void sharedWorldIsNotPublicToStrangers() {
        World w = world(10, "SHARED", user(1));
        when(members.findByWorldIdAndUserId(10L, 5L)).thenReturn(Optional.empty());
        assertFalse(access.canView(w, user(5)));
    }
}
