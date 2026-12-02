package com.vibesphere.api.humanity;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;

/** Request and response shapes for the Humanity Mind API. */
public final class HmDtos {
    private HmDtos() {}

    public record SpaceRequest(@NotBlank @Size(max = 160) String title, @Size(max = 4000) String description,
                               @Size(max = 60) String topic, @Pattern(regexp = "PRIVATE|SHARED|PUBLIC") String visibility) {}
    public record MemberRequest(@NotBlank @Pattern(regexp = "MEMBER|MODERATOR") String role) {}
    public record EntryRequest(@NotBlank @Pattern(regexp = "IDEA|PROPOSAL|CONTRIBUTION|DISCUSSION") String kind,
                               @NotBlank @Size(max = 200) String title, @NotBlank @Size(max = 8000) String body) {}
    public record EntryUpdate(@NotBlank @Size(max = 200) String title, @NotBlank @Size(max = 8000) String body) {}
    public record CommentRequest(@NotBlank @Size(max = 2000) String body) {}
    public record VoteRequest(@NotNull @Min(-1) @Max(1) Integer value) {}
    public record SourceRequest(@NotBlank @Size(max = 200) String label, @Size(max = 2048) String url, @Size(max = 1000) String note) {}
    public record DecisionRequest(@NotBlank @Pattern(regexp = "ACCEPTED|REJECTED|OPEN") String status) {}
    public record ReportRequest(@NotBlank @Size(max = 100) String reason, @Size(max = 1000) String details) {}

    public record SpaceSummary(Long id, String title, String description, String topic, String visibility, Long ownerId,
                               String myAccess, Instant createdAt, Instant updatedAt) {}
    public record MemberDto(Long userId, String role) {}
    public record Tally(int score, int up, int down, int myVote) {}
    public record EntryDto(Long id, Long spaceId, Long authorId, String kind, String title, String body, String status,
                           boolean hidden, boolean aiGenerated, Instant createdAt, Tally votes, int sourceCount) {}
    public record CommentDto(Long id, Long entryId, Long authorId, String body, boolean hidden, Instant createdAt) {}
    public record SourceDto(Long id, String label, String url, String note, Long addedBy) {}
    public record EntryDetail(EntryDto entry, List<CommentDto> comments, List<SourceDto> sources) {}
    public record SpaceDetail(SpaceSummary space, List<MemberDto> members, long openProposals) {}
    public record GeneratedSummary(boolean generated, String provider, String note, int totalEntries,
                                   java.util.Map<String, Integer> byKind, List<String> topEntries, List<String> openProposals) {}
    public record Dashboard(int spaces, long myEntries, long openProposalsInMySpaces) {}
}
