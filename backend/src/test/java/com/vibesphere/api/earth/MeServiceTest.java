package com.vibesphere.api.earth;

import com.vibesphere.api.audit.AuditService;
import com.vibesphere.api.earth.MeDtos.*;
import com.vibesphere.api.notify.NotificationService;
import com.vibesphere.api.safety.ReportRepository;
import com.vibesphere.api.security.Role;
import com.vibesphere.api.user.AppUser;
import com.vibesphere.api.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Authorization and integrity tests for MeService with mocked repositories. Run by Maven Surefire. */
class MeServiceTest {
    static final long OWNER = 1, REVIEWER = 2, MEMBER = 3, STRANGER = 4, COORD = 5;

    MeRepositories.Missions missions = mock(MeRepositories.Missions.class);
    MeRepositories.Members members = mock(MeRepositories.Members.class);
    MeRepositories.Milestones milestones = mock(MeRepositories.Milestones.class);
    MeRepositories.Updates updates = mock(MeRepositories.Updates.class);
    MeRepositories.Evidence evidence = mock(MeRepositories.Evidence.class);
    MeRepositories.Impacts impacts = mock(MeRepositories.Impacts.class);
    MeRepositories.ImpactEvidenceLinks links = mock(MeRepositories.ImpactEvidenceLinks.class);
    MeRepositories.Reviews reviews = mock(MeRepositories.Reviews.class);
    UserRepository users = mock(UserRepository.class);
    ReportRepository reports = mock(ReportRepository.class);
    AuditService audit = mock(AuditService.class);
    NotificationService notifications = mock(NotificationService.class);
    MeService svc;

    @BeforeEach void setUp() {
        svc = new MeService(missions, members, milestones, updates, evidence, impacts, links, reviews, new MeAccess(members, users), users, reports, audit, notifications);
        when(impacts.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(members.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(evidence.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(missions.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(updates.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    static <T> T make(Class<T> c) throws Exception { Constructor<T> k = c.getDeclaredConstructor(); k.setAccessible(true); return k.newInstance(); }

    MeMission mission(long id, String visibility) throws Exception {
        MeMission m = make(MeMission.class);
        m.id = id; m.ownerId = OWNER; m.visibility = visibility; m.title = "t"; m.status = "ACTIVE";
        when(missions.findLive(id)).thenReturn(Optional.of(m));
        return m;
    }
    void role(long mission, long user, String role) { when(members.findByMissionIdAndUserId(mission, user)).thenReturn(Optional.of(new MeMember(mission, user, role))); }

    MeImpact impact(long id, long mission, long reportedBy, String status) throws Exception {
        MeImpact i = make(MeImpact.class);
        i.id = id; i.missionId = mission; i.reportedBy = reportedBy; i.status = status; i.category = "trees"; i.unit = "count";
        i.value = new BigDecimal("10"); i.explanation = "x"; i.method = "Site visit";
        when(impacts.findById(id)).thenReturn(Optional.of(i));
        return i;
    }

    static void assertStatus(HttpStatus expected, org.junit.jupiter.api.function.Executable call) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, call);
        assertEquals(expected.value(), e.getStatusCode().value());
    }

    ImpactRequest report(boolean estimated, String method) {
        return new ImpactRequest("trees", new BigDecimal("50"), "count", method, null, null, "Counted on site", estimated, null);
    }

    // ---------- visibility ----------
    @Test void strangerCannotSeePrivateMission() throws Exception {
        mission(10, "PRIVATE");
        assertStatus(HttpStatus.NOT_FOUND, () -> svc.detail(STRANGER, 10L));
    }
    @Test void strangerCannotJoinPrivateMission() throws Exception {
        mission(10, "PRIVATE");
        assertStatus(HttpStatus.NOT_FOUND, () -> svc.join(STRANGER, 10L));
    }
    @Test void strangerCannotSeeSharedMissionButMemberCan() throws Exception {
        mission(11, "SHARED");
        assertStatus(HttpStatus.NOT_FOUND, () -> svc.listEvidence(STRANGER, 11L));
        role(11, MEMBER, "MEMBER");
        assertTrue(svc.listEvidence(MEMBER, 11L).isEmpty());
    }

    // ---------- permissions ----------
    @Test void publicReaderCannotAddEvidenceOrImpact() throws Exception {
        mission(12, "PUBLIC");
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.addEvidence(STRANGER, 12L, new EvidenceRequest("e", "https://example.org", null, null)));
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.reportImpact(STRANGER, 12L, report(false, null)));
    }
    @Test void memberCannotManageMissionOrMembers() throws Exception {
        mission(13, "PUBLIC");
        role(13, MEMBER, "MEMBER");
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.changeStatus(MEMBER, 13L, "PAUSED"));
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.setMember(MEMBER, 13L, "someone", "REVIEWER"));
    }
    @Test void coordinatorCannotManageMembersOrDelete() throws Exception {
        mission(14, "PUBLIC");
        role(14, COORD, "COORDINATOR");
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.setMember(COORD, 14L, "someone", "REVIEWER"));
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.deleteMission(COORD, 14L));
    }
    @Test void readerJoiningPublicMissionBecomesMember() throws Exception {
        mission(15, "PUBLIC");
        AppUser u = mock(AppUser.class);
        when(u.getId()).thenReturn(STRANGER);
        when(users.findById(STRANGER)).thenReturn(Optional.of(u));
        svc.join(STRANGER, 15L);
        verify(members).save(any());
    }

    // ---------- mission status ----------
    @Test void completedMissionCannotBeReopened() throws Exception {
        MeMission m = mission(16, "PUBLIC");
        m.status = "COMPLETED";
        assertStatus(HttpStatus.CONFLICT, () -> svc.changeStatus(OWNER, 16L, "ACTIVE"));
    }

    // ---------- impact integrity ----------
    @Test void newImpactIsReportedOrEstimatedNeverVerified() throws Exception {
        mission(20, "PUBLIC");
        role(20, MEMBER, "MEMBER");
        assertEquals("REPORTED", svc.reportImpact(MEMBER, 20L, report(false, null)).status());
        assertEquals("ESTIMATED", svc.reportImpact(MEMBER, 20L, report(true, "Model X")).status());
    }
    @Test void estimateWithoutMethodIsRejected() throws Exception {
        mission(20, "PUBLIC");
        role(20, MEMBER, "MEMBER");
        assertStatus(HttpStatus.BAD_REQUEST, () -> svc.reportImpact(MEMBER, 20L, report(true, " ")));
    }
    @Test void impactDtoCarriesHonestStatusLabel() throws Exception {
        mission(20, "PUBLIC");
        role(20, MEMBER, "MEMBER");
        assertTrue(svc.reportImpact(MEMBER, 20L, report(false, null)).statusLabel().contains("not independently verified"));
    }
    @Test void reviewerCannotVerifyOwnFigure() throws Exception {
        mission(21, "PUBLIC");
        role(21, REVIEWER, "REVIEWER");
        impact(100, 21, REVIEWER, "REPORTED");
        assertStatus(HttpStatus.BAD_REQUEST, () -> svc.review(REVIEWER, 21L, 100L, new ReviewRequest("VERIFIED", "ok", null)));
    }
    @Test void ownerAndMemberCannotReview() throws Exception {
        mission(22, "PUBLIC");
        role(22, MEMBER, "MEMBER");
        impact(101, 22, MEMBER + 100, "REPORTED");
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.review(OWNER, 22L, 101L, new ReviewRequest("VERIFIED", "ok", null)));
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.review(MEMBER, 22L, 101L, new ReviewRequest("VERIFIED", "ok", null)));
    }
    @Test void verificationNeedsEvidence() throws Exception {
        mission(23, "PUBLIC");
        role(23, REVIEWER, "REVIEWER");
        impact(102, 23, MEMBER, "REPORTED");
        when(links.countByImpactId(102L)).thenReturn(0L);
        assertStatus(HttpStatus.CONFLICT, () -> svc.review(REVIEWER, 23L, 102L, new ReviewRequest("VERIFIED", "ok", null)));
    }
    @Test void reviewerVerifiesWithEvidenceAndHistoryIsAppended() throws Exception {
        mission(24, "PUBLIC");
        role(24, REVIEWER, "REVIEWER");
        MeImpact i = impact(103, 24, MEMBER, "REPORTED");
        when(links.countByImpactId(103L)).thenReturn(1L);
        ImpactDto dto = svc.review(REVIEWER, 24L, 103L, new ReviewRequest("VERIFIED", "Checked on site", null));
        assertEquals("VERIFIED", dto.status());
        assertEquals(Long.valueOf(REVIEWER), i.verifiedBy);
        assertNotNull(i.verifiedAt);
        verify(reviews).save(any());
    }
    @Test void editingVerifiedValueRemovesVerification() throws Exception {
        mission(25, "PUBLIC");
        role(25, MEMBER, "MEMBER");
        MeImpact i = impact(104, 25, MEMBER, "VERIFIED");
        i.verifiedBy = REVIEWER; i.verifiedAt = java.time.Instant.now();
        ImpactDto dto = svc.editImpact(MEMBER, 25L, 104L, new ImpactRequest("trees", new BigDecimal("999"), "count", "Site visit", null, null, "x", false, null));
        assertEquals("REPORTED", dto.status());
        assertNull(i.verifiedBy);
        assertNull(i.verifiedAt);
    }
    @Test void onlyTheReporterCanEditAFigure() throws Exception {
        mission(26, "PUBLIC");
        role(26, MEMBER, "MEMBER");
        role(26, COORD, "COORDINATOR");
        impact(105, 26, MEMBER, "REPORTED");
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.editImpact(COORD, 26L, 105L, report(false, null)));
    }
    @Test void removingLastEvidenceRevertsAVerifiedFigure() throws Exception {
        mission(27, "PUBLIC");
        role(27, MEMBER, "MEMBER");
        MeEvidence e = make(MeEvidence.class);
        e.id = 7L; e.missionId = 27L; e.submittedBy = MEMBER;
        when(evidence.findById(7L)).thenReturn(Optional.of(e));
        MeImpactEvidence link = new MeImpactEvidence(106L, 7L);
        when(links.findByEvidenceId(7L)).thenReturn(List.of(link));
        MeImpact i = impact(106, 27, MEMBER + 10, "VERIFIED");
        when(links.countByImpactId(106L)).thenReturn(0L);
        svc.removeEvidence(MEMBER, 27L, 7L);
        assertEquals("REPORTED", i.status);
        assertNull(i.verifiedBy);
    }
    @Test void evidenceMustBeHttpsOrNote() throws Exception {
        mission(28, "PUBLIC");
        role(28, MEMBER, "MEMBER");
        assertStatus(HttpStatus.BAD_REQUEST, () -> svc.addEvidence(MEMBER, 28L, new EvidenceRequest("e", "http://example.org", null, null)));
        assertStatus(HttpStatus.BAD_REQUEST, () -> svc.addEvidence(MEMBER, 28L, new EvidenceRequest("e", null, null, null)));
    }
    @Test void impactFromAnotherMissionIsNotFound() throws Exception {
        mission(29, "PUBLIC");
        role(29, REVIEWER, "REVIEWER");
        impact(107, 999, MEMBER, "REPORTED");
        assertStatus(HttpStatus.NOT_FOUND, () -> svc.review(REVIEWER, 29L, 107L, new ReviewRequest("VERIFIED", "ok", null)));
    }
    // ---------- notifications are raised by real events ----------
    @Test void joiningNotifiesTheOwner() throws Exception {
        mission(40, "PUBLIC");
        AppUser u = mock(AppUser.class);
        when(users.findById(STRANGER)).thenReturn(Optional.of(u));
        svc.join(STRANGER, 40L);
        verify(notifications).notify(eq(OWNER), eq(STRANGER), eq("ME_JOINED"), eq("ME_MISSION"), eq(40L), any(), any());
    }
    @Test void replyingNotifiesTheParentAuthor() throws Exception {
        mission(41, "PUBLIC");
        MeUpdate parent = make(MeUpdate.class);
        parent.id = 8L; parent.missionId = 41L; parent.authorId = MEMBER; parent.hidden = false;
        when(updates.findById(8L)).thenReturn(Optional.of(parent));
        svc.postUpdate(STRANGER, 41L, new UpdateRequest("I agree", 8L));
        verify(notifications).notify(eq(MEMBER), eq(STRANGER), eq("ME_UPDATE_REPLY"), eq("ME_MISSION"), eq(41L), eq("ME_UPDATE"), any());
    }
    @Test void reviewNotifiesTheReporter() throws Exception {
        mission(42, "PUBLIC");
        role(42, REVIEWER, "REVIEWER");
        impact(120, 42, MEMBER, "REPORTED");
        when(links.countByImpactId(120L)).thenReturn(1L);
        svc.review(REVIEWER, 42L, 120L, new ReviewRequest("VERIFIED", "ok", null));
        verify(notifications).notify(eq(MEMBER), eq(REVIEWER), eq("ME_IMPACT_REVIEWED"), eq("ME_MISSION"), eq(42L), eq("ME_IMPACT"), eq(120L));
    }

    @Test void cannotReportOwnContent() throws Exception {
        mission(30, "PUBLIC");
        assertStatus(HttpStatus.BAD_REQUEST, () -> svc.reportMission(OWNER, 30L, new ReportRequest("spam", null)));
    }
}
