package com.vibesphere.api.security;

import com.vibesphere.api.audit.AuditService;
import com.vibesphere.api.user.AppUser;
import com.vibesphere.api.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RoleServiceTest {
    private UserRepository users;
    private AuditService audit;
    private RoleService svc;

    private static AppUser user(long id, Role role) {
        AppUser u = new AppUser();
        org.springframework.test.util.ReflectionTestUtils.setField(u, "id", id);
        u.setRole(role);
        return u;
    }

    @BeforeEach void setUp() {
        users = mock(UserRepository.class);
        audit = mock(AuditService.class);
        svc = new RoleService(users, audit, "owner@example.com");
    }

    private int status(Runnable r) { return assertThrows(ResponseStatusException.class, r::run).getStatusCode().value(); }

    @Test void bootstrapEmailBecomesOwnerOnlyWhileNoOwnerExists() {
        when(users.existsByRole("OWNER")).thenReturn(false);
        assertEquals(Role.OWNER, svc.initialRoleFor("Owner@Example.com"));
        assertEquals(Role.CONTRIBUTOR, svc.initialRoleFor("someone@else.com"));
        when(users.existsByRole("OWNER")).thenReturn(true);
        assertEquals(Role.CONTRIBUTOR, svc.initialRoleFor("owner@example.com"));
    }

    @Test void nonAdminsCannotChangeRoles() {
        assertEquals(403, status(() -> svc.changeRole(user(1, Role.MODERATOR), 2L, Role.VIEWER)));
    }

    @Test void adminCannotGrantAdminButOwnerCan() {
        AppUser target = user(2, Role.CONTRIBUTOR);
        when(users.findById(2L)).thenReturn(Optional.of(target));
        assertEquals(403, status(() -> svc.changeRole(user(1, Role.ADMIN), 2L, Role.ADMIN)));
        svc.changeRole(user(1, Role.OWNER), 2L, Role.ADMIN);
        assertEquals(Role.ADMIN, target.getRole());
        verify(audit).record(eq(1L), eq("ROLE_CHANGED"), anyString(), eq(2L), anyString());
    }

    @Test void adminCannotTouchAnotherAdmin() {
        when(users.findById(2L)).thenReturn(Optional.of(user(2, Role.ADMIN)));
        assertEquals(403, status(() -> svc.changeRole(user(1, Role.ADMIN), 2L, Role.VIEWER)));
    }

    @Test void adminCanPromoteToModerator() {
        AppUser target = user(2, Role.CONTRIBUTOR);
        when(users.findById(2L)).thenReturn(Optional.of(target));
        svc.changeRole(user(1, Role.ADMIN), 2L, Role.MODERATOR);
        assertEquals(Role.MODERATOR, target.getRole());
    }

    @Test void cannotChangeOwnRole() {
        when(users.findById(1L)).thenReturn(Optional.of(user(1, Role.OWNER)));
        assertEquals(400, status(() -> svc.changeRole(user(1, Role.OWNER), 1L, Role.VIEWER)));
    }

    @Test void lastOwnerCannotBeDemoted() {
        when(users.findById(2L)).thenReturn(Optional.of(user(2, Role.OWNER)));
        when(users.countByRole("OWNER")).thenReturn(1L);
        assertEquals(409, status(() -> svc.changeRole(user(1, Role.OWNER), 2L, Role.ADMIN)));
    }
}
