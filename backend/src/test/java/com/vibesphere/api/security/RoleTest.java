package com.vibesphere.api.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RoleTest {
    @Test void higherRolesImplyLowerOnes() {
        assertTrue(Role.OWNER.atLeast(Role.ADMIN));
        assertTrue(Role.MODERATOR.atLeast(Role.CONTRIBUTOR));
        assertFalse(Role.VIEWER.atLeast(Role.CONTRIBUTOR));
        assertFalse(Role.CONTRIBUTOR.atLeast(Role.MODERATOR));
    }

    @Test void outranksIsStrict() {
        assertTrue(Role.ADMIN.outranks(Role.MODERATOR));
        assertFalse(Role.ADMIN.outranks(Role.ADMIN));
    }

    @Test void authoritiesIncludeEveryRoleBelow() {
        assertEquals(java.util.List.of("ROLE_VIEWER", "ROLE_CONTRIBUTOR"), Role.CONTRIBUTOR.authorities());
        assertTrue(Role.MODERATOR.authorities().contains("ROLE_CONTRIBUTOR"));
        assertTrue(Role.MODERATOR.authorities().contains("ROLE_MODERATOR"));
        assertFalse(Role.MODERATOR.authorities().contains("ROLE_ADMIN"));
        assertEquals(6, Role.OWNER.authorities().size());
    }

    @Test void viewerCannotCreateButContributorCan() {
        assertFalse(Role.VIEWER.authorities().contains("ROLE_CONTRIBUTOR"));
        assertTrue(Role.CONTRIBUTOR.authorities().contains("ROLE_CONTRIBUTOR"));
    }

    @Test void parseFallsBackInsteadOfThrowing() {
        assertEquals(Role.ADMIN, Role.parse(" admin ", Role.VIEWER));
        assertEquals(Role.VIEWER, Role.parse("nonsense", Role.VIEWER));
        assertEquals(Role.VIEWER, Role.parse(null, Role.VIEWER));
    }
}
