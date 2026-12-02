package com.vibesphere.api.life;

import com.vibesphere.api.audit.AuditService;
import com.vibesphere.api.life.LifeDtos.*;
import com.vibesphere.api.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Backend enforcement of ownership and privacy, with mocked repositories (no database). */
class LifeServicePrivacyTest {
    private final LifeRepositories.Journeys journeys = mock(LifeRepositories.Journeys.class);
    private final LifeRepositories.Members members = mock(LifeRepositories.Members.class);
    private final LifeRepositories.Branches branches = mock(LifeRepositories.Branches.class);
    private final LifeRepositories.Goals goals = mock(LifeRepositories.Goals.class);
    private final LifeRepositories.Milestones milestones = mock(LifeRepositories.Milestones.class);
    private final LifeRepositories.Decisions decisions = mock(LifeRepositories.Decisions.class);
    private final LifeRepositories.Habits habits = mock(LifeRepositories.Habits.class);
    private final LifeRepositories.Checkins checkins = mock(LifeRepositories.Checkins.class);
    private final LifeRepositories.Reflections reflections = mock(LifeRepositories.Reflections.class);
    private final LifeRepositories.Activities activities = mock(LifeRepositories.Activities.class);
    private final UserRepository users = mock(UserRepository.class);
    private final AuditService audit = mock(AuditService.class);
    private LifeService svc;
    private LifeJourney journey;

    private static <T> T make(Class<T> type) throws Exception {
        java.lang.reflect.Constructor<T> c = type.getDeclaredConstructor();
        c.setAccessible(true);
        return c.newInstance();
    }

    @BeforeEach void setUp() throws Exception {
        svc = new LifeService(journeys, members, branches, goals, milestones, decisions, habits, checkins, reflections,
                activities, new LifeAccess(members), users, audit);
        journey = make(LifeJourney.class);
        journey.id = 1L; journey.ownerId = 10L; journey.visibility = "PRIVATE";
        when(journeys.findLive(1L)).thenReturn(Optional.of(journey));
        when(members.findByJourneyIdAndUserId(anyLong(), anyLong())).thenReturn(Optional.empty());
    }

    private static void assertStatus(HttpStatus expected, Runnable r) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, r::run);
        assertEquals(expected.value(), e.getStatusCode().value());
    }

    @Test void strangerGetsNotFoundForPrivateJourney() {
        assertStatus(HttpStatus.NOT_FOUND, () -> svc.detail(99L, 1L));
        assertStatus(HttpStatus.NOT_FOUND, () -> svc.timeline(99L, 1L));
        assertStatus(HttpStatus.NOT_FOUND, () -> svc.activity(99L, 1L, 10));
    }

    @Test void viewerMemberCannotEdit() {
        when(members.findByJourneyIdAndUserId(1L, 30L)).thenReturn(Optional.of(new LifeMember(1L, 30L, "VIEWER")));
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.addGoal(30L, 1L, new GoalRequest(null, null, "g", null, null, null, null)));
        verify(goals, never()).save(any());
    }

    @Test void onlyOwnerCanDeleteOrShare() {
        when(members.findByJourneyIdAndUserId(1L, 20L)).thenReturn(Optional.of(new LifeMember(1L, 20L, "EDITOR")));
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.delete(20L, 1L));
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.setMember(20L, 1L, "someone", "EDITOR"));
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.update(20L, 1L, new JourneyRequest("t", null, "PUBLIC", null)));
        assertNull(journey.deletedAt);
    }

    @Test void deleteByOwnerIsSoftAndAudited() {
        svc.delete(10L, 1L);
        assertNotNull(journey.deletedAt);
        verify(audit).record(eq(10L), eq("LIFE_JOURNEY_DELETED"), eq("LIFE_JOURNEY"), eq(1L), any());
    }

    @Test void goalCannotPointAtAnotherJourneysBranch() throws Exception {
        LifeBranch foreign = make(LifeBranch.class);
        foreign.id = 5L; foreign.journeyId = 2L;
        when(branches.findById(5L)).thenReturn(Optional.of(foreign));
        assertStatus(HttpStatus.BAD_REQUEST, () -> svc.addGoal(10L, 1L, new GoalRequest(5L, null, "g", null, null, null, null)));
        verify(goals, never()).save(any());
    }

    @Test void futureCheckinIsRejected() throws Exception {
        LifeHabit h = make(LifeHabit.class);
        h.id = 7L; h.journeyId = 1L; h.title = "run";
        when(habits.findById(7L)).thenReturn(Optional.of(h));
        assertStatus(HttpStatus.BAD_REQUEST, () -> svc.checkin(10L, 7L, java.time.LocalDate.now().plusDays(2)));
        verify(checkins, never()).save(any());
    }

    @Test void unsafeAttachmentIsRejected() {
        assertStatus(HttpStatus.BAD_REQUEST, () -> svc.addReflection(10L, 1L,
                new ReflectionRequest("REFLECTION", "text", "javascript:alert(1)", false)));
        verify(reflections, never()).save(any());
    }

    @Test void ownerCannotDeleteSomeoneElsesJournalEntry() throws Exception {
        LifeReflection r = make(LifeReflection.class);
        r.id = 3L; r.journeyId = 1L; r.authorId = 20L; r.kind = "JOURNAL";
        when(reflections.findById(3L)).thenReturn(Optional.of(r));
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.deleteReflection(10L, 3L));
        verify(reflections, never()).delete(any());
    }

    @Test void journalEntriesAreFilteredByRepositoryQueryForTheViewer() {
        when(reflections.findReadable(1L, 10L)).thenReturn(java.util.List.of());
        assertTrue(svc.listReflections(10L, 1L).isEmpty());
        verify(reflections).findReadable(1L, 10L);
    }
}
