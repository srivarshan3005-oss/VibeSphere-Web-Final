package com.vibesphere.api.humanity;

import com.vibesphere.api.audit.AuditService;
import com.vibesphere.api.humanity.HmDtos.*;
import com.vibesphere.api.safety.ReportRepository;
import com.vibesphere.api.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Backend enforcement of membership, moderation, voting and privacy rules with mocked repositories (no database). */
class HmServicePrivacyTest {
    private final HmRepositories.Spaces spaces = mock(HmRepositories.Spaces.class);
    private final HmRepositories.Members members = mock(HmRepositories.Members.class);
    private final HmRepositories.Entries entries = mock(HmRepositories.Entries.class);
    private final HmRepositories.Comments comments = mock(HmRepositories.Comments.class);
    private final HmRepositories.Votes votes = mock(HmRepositories.Votes.class);
    private final HmRepositories.Sources sources = mock(HmRepositories.Sources.class);
    private final UserRepository users = mock(UserRepository.class);
    private final ReportRepository reports = mock(ReportRepository.class);
    private final AuditService audit = mock(AuditService.class);
    private HmService svc;
    private HmSpace space;

    private static <T> T make(Class<T> type) throws Exception {
        java.lang.reflect.Constructor<T> c = type.getDeclaredConstructor();
        c.setAccessible(true);
        return c.newInstance();
    }

    private HmEntry entry(long id, long author, String kind) throws Exception {
        HmEntry e = make(HmEntry.class);
        e.id = id; e.spaceId = 1L; e.authorId = author; e.kind = kind; e.title = "t"; e.body = "b";
        when(entries.findById(id)).thenReturn(Optional.of(e));
        return e;
    }

    @BeforeEach void setUp() throws Exception {
        svc = new HmService(spaces, members, entries, comments, votes, sources, new HmAccess(members), users, reports, audit);
        space = make(HmSpace.class);
        space.id = 1L; space.ownerId = 10L; space.visibility = "PRIVATE";
        when(spaces.findLive(1L)).thenReturn(Optional.of(space));
        when(members.findBySpaceIdAndUserId(anyLong(), anyLong())).thenReturn(Optional.empty());
        when(votes.findMine(any(), any())).thenReturn(java.util.List.of());
        when(votes.tally(any())).thenReturn(java.util.List.of());
    }

    private static void assertStatus(HttpStatus expected, Runnable r) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, r::run);
        assertEquals(expected.value(), e.getStatusCode().value());
    }

    @Test void strangerGets404ForPrivateSpaceAndItsEntries() throws Exception {
        entry(5, 10, "IDEA");
        assertStatus(HttpStatus.NOT_FOUND, () -> svc.spaceDetail(99L, 1L));
        assertStatus(HttpStatus.NOT_FOUND, () -> svc.listEntries(99L, 1L, "", 0, 20));
        assertStatus(HttpStatus.NOT_FOUND, () -> svc.entryDetail(99L, 5L));
        assertStatus(HttpStatus.NOT_FOUND, () -> svc.summary(99L, 1L));
    }

    @Test void hiddenEntryIsInvisibleToOrdinaryMembers() throws Exception {
        HmEntry e = entry(5, 20, "IDEA");
        e.hidden = true;
        when(members.findBySpaceIdAndUserId(1L, 30L)).thenReturn(Optional.of(new HmMember(1L, 30L, "MEMBER")));
        assertStatus(HttpStatus.NOT_FOUND, () -> svc.entryDetail(30L, 5L));
    }

    @Test void memberCannotModerate() throws Exception {
        entry(5, 20, "PROPOSAL");
        when(members.findBySpaceIdAndUserId(1L, 30L)).thenReturn(Optional.of(new HmMember(1L, 30L, "MEMBER")));
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.setHidden(30L, 5L, true));
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.decide(30L, 5L, "ACCEPTED"));
    }

    @Test void moderatorCanDecideProposalButNotAnIdea() throws Exception {
        entry(5, 20, "PROPOSAL");
        entry(6, 20, "IDEA");
        when(members.findBySpaceIdAndUserId(1L, 40L)).thenReturn(Optional.of(new HmMember(1L, 40L, "MODERATOR")));
        assertEquals("ACCEPTED", svc.decide(40L, 5L, "ACCEPTED").status());
        assertStatus(HttpStatus.BAD_REQUEST, () -> svc.decide(40L, 6L, "ACCEPTED"));
    }

    @Test void nonMemberCannotPostInSharedSpace() {
        space.visibility = "SHARED";
        assertStatus(HttpStatus.NOT_FOUND, () -> svc.createEntry(99L, 1L, new EntryRequest("IDEA", "t", "b")));
        verify(entries, never()).save(any());
    }

    @Test void cannotVoteOnOwnEntryOrOnDiscussion() throws Exception {
        entry(5, 10, "IDEA");
        entry(6, 20, "DISCUSSION");
        assertStatus(HttpStatus.BAD_REQUEST, () -> svc.vote(10L, 5L, 1));
        assertStatus(HttpStatus.BAD_REQUEST, () -> svc.vote(10L, 6L, 1));
        verify(votes, never()).save(any());
    }

    @Test void onlyAuthorCanEditEntry() throws Exception {
        entry(5, 20, "IDEA");
        when(members.findBySpaceIdAndUserId(1L, 40L)).thenReturn(Optional.of(new HmMember(1L, 40L, "MODERATOR")));
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.updateEntry(40L, 5L, new EntryUpdate("x", "y")));
    }

    @Test void sourceMustBeHttpsAndAddedByAuthorOrModerator() throws Exception {
        entry(5, 20, "IDEA");
        when(members.findBySpaceIdAndUserId(1L, 20L)).thenReturn(Optional.of(new HmMember(1L, 20L, "MEMBER")));
        when(members.findBySpaceIdAndUserId(1L, 30L)).thenReturn(Optional.of(new HmMember(1L, 30L, "MEMBER")));
        assertStatus(HttpStatus.BAD_REQUEST, () -> svc.addSource(20L, 5L, new SourceRequest("paper", "http://x.org", null)));
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.addSource(30L, 5L, new SourceRequest("paper", "https://x.org", null)));
        verify(sources, never()).save(any());
    }

    @Test void cannotReportOwnContent() throws Exception {
        entry(5, 20, "IDEA");
        when(members.findBySpaceIdAndUserId(1L, 20L)).thenReturn(Optional.of(new HmMember(1L, 20L, "MEMBER")));
        assertStatus(HttpStatus.BAD_REQUEST, () -> svc.reportEntry(20L, 5L, new ReportRequest("spam", null)));
        verify(reports, never()).save(any());
    }

    @Test void onlyOwnerCanDeleteSpaceOrManageMembers() {
        when(members.findBySpaceIdAndUserId(1L, 40L)).thenReturn(Optional.of(new HmMember(1L, 40L, "MODERATOR")));
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.deleteSpace(40L, 1L));
        assertStatus(HttpStatus.FORBIDDEN, () -> svc.setMember(40L, 1L, "someone", "MODERATOR"));
        assertNull(space.deletedAt);
    }
}
