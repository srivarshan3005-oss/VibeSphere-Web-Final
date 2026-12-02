package com.vibesphere.api.safety;

import com.vibesphere.api.audit.AuditService;
import com.vibesphere.api.auth.SessionService;
import com.vibesphere.api.comment.CommentRepository;
import com.vibesphere.api.post.LikeRepository;
import com.vibesphere.api.post.PostRepository;
import com.vibesphere.api.security.Role;
import com.vibesphere.api.user.AppUser;
import com.vibesphere.api.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ModerationServiceTest {
    private ReportRepository reports; private UserRepository users; private SessionService sessions; private AuditService audit;
    private ModerationService svc;

    private static AppUser user(long id, Role role) {
        AppUser u = new AppUser();
        ReflectionTestUtils.setField(u, "id", id);
        u.setRole(role);
        return u;
    }
    private Report report(String type, long target) {
        Report r = new Report(user(9, Role.CONTRIBUTOR), type, target, "spam", null);
        ReflectionTestUtils.setField(r, "id", 5L);
        when(reports.findById(5L)).thenReturn(Optional.of(r));
        return r;
    }

    @BeforeEach void setUp() {
        reports = mock(ReportRepository.class); users = mock(UserRepository.class);
        sessions = mock(SessionService.class); audit = mock(AuditService.class);
        svc = new ModerationService(reports, mock(PostRepository.class), mock(CommentRepository.class), mock(LikeRepository.class), users, sessions, audit);
    }

    @Test void contributorsCannotResolveReports() {
        report("POST", 1);
        assertEquals(403, assertThrows(ResponseStatusException.class, () -> svc.resolve(user(1, Role.CONTRIBUTOR), 5L, "DISMISS", null)).getStatusCode().value());
    }

    @Test void dismissClosesTheReportAndIsAudited() {
        Report r = report("POST", 1);
        svc.resolve(user(1, Role.MODERATOR), 5L, "DISMISS", " not an issue ");
        assertEquals("DISMISSED", r.getStatus());
        assertEquals("not an issue", r.getResolutionNote());
        assertEquals(1L, r.getReviewedBy());
        verify(audit).record(eq(1L), eq("REPORT_DISMISS"), eq("REPORT"), eq(5L), anyString());
    }

    @Test void aResolvedReportCannotBeResolvedTwice() {
        report("POST", 1);
        svc.resolve(user(1, Role.MODERATOR), 5L, "DISMISS", null);
        assertEquals(409, assertThrows(ResponseStatusException.class, () -> svc.resolve(user(1, Role.MODERATOR), 5L, "DISMISS", null)).getStatusCode().value());
    }

    @Test void moderatorCannotDeactivateAnAdmin() {
        report("USER", 2);
        when(users.findById(2L)).thenReturn(Optional.of(user(2, Role.ADMIN)));
        assertEquals(403, assertThrows(ResponseStatusException.class, () -> svc.resolve(user(1, Role.MODERATOR), 5L, "DEACTIVATE_USER", null)).getStatusCode().value());
        verify(sessions, never()).revokeAllSessions(any(), any(), anyString());
    }

    @Test void deactivatingAUserRevokesTheirSessions() {
        report("USER", 2);
        AppUser target = user(2, Role.CONTRIBUTOR);
        when(users.findById(2L)).thenReturn(Optional.of(target));
        svc.resolve(user(1, Role.MODERATOR), 5L, "DEACTIVATE_USER", null);
        assertFalse(target.isActive());
        verify(sessions).revokeAllSessions(eq(target), eq(1L), anyString());
    }

    @Test void removeContentRejectsUserReports() {
        report("USER", 2);
        assertEquals(400, assertThrows(ResponseStatusException.class, () -> svc.resolve(user(1, Role.MODERATOR), 5L, "REMOVE_CONTENT", null)).getStatusCode().value());
    }
}
