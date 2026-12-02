package com.vibesphere.api.earth;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Request and response shapes for the Mission Earth API. */
public final class MeDtos {
    private MeDtos() {}

    // ----- requests -----
    public record MissionRequest(@NotBlank @Size(max = 160) String title, @Size(max = 4000) String summary,
                                 @Pattern(regexp = "MISSION|INITIATIVE|RESTORATION") String kind, @Size(max = 60) String topic,
                                 @Size(max = 120) String regionText, @Pattern(regexp = "PRIVATE|SHARED|PUBLIC") String visibility,
                                 Long version) {}
    public record StatusRequest(@NotBlank String status) {}
    public record MemberRequest(@NotBlank @Pattern(regexp = "MEMBER|COORDINATOR|REVIEWER") String role) {}
    public record MilestoneRequest(@NotBlank @Size(max = 160) String title, LocalDate dueDate) {}
    public record UpdateRequest(@NotBlank @Size(max = 4000) String body, Long parentId) {}
    public record EvidenceRequest(@NotBlank @Size(max = 160) String label, @Size(max = 500) String url,
                                  @Size(max = 2000) String note, LocalDate collectedOn) {}
    public record ImpactRequest(@NotBlank @Size(max = 60) String category, @NotNull BigDecimal value, @NotBlank @Size(max = 30) String unit,
                                @Size(max = 1000) String method, @Size(max = 500) String source, LocalDate measuredOn,
                                @NotBlank @Size(max = 1000) String explanation, boolean estimated, List<Long> evidenceIds) {}
    public record ReviewRequest(@NotBlank @Pattern(regexp = "VERIFIED|REJECTED|CORRECTION_REQUESTED") String decision,
                                @NotBlank @Size(max = 1000) String note, @Size(max = 1000) String method) {}
    public record ReportRequest(@NotBlank @Size(max = 200) String reason, @Size(max = 1000) String details) {}

    // ----- responses -----
    public record MissionSummary(Long id, String title, String summary, String kind, String topic, String regionText, String status,
                                 String visibility, Long ownerId, String ownerUsername, Instant createdAt, Instant updatedAt,
                                 String myLevel, Long version) {}
    public record MemberDto(Long userId, String username, String displayName, String role) {}
    public record MilestoneDto(Long id, String title, LocalDate dueDate, String status, Instant completedAt, boolean overdue) {}
    public record ProgressDto(int done, int total, boolean hasData, int percent) {}
    public record TotalLine(String category, String unit, String status, String statusLabel, BigDecimal total) {}
    public record MissionDetail(MissionSummary mission, List<MemberDto> members, List<MilestoneDto> milestones, ProgressDto progress,
                                List<TotalLine> impactTotals, String integrityNote) {}
    public record UpdateDto(Long id, Long authorId, String authorUsername, Long parentId, String body, boolean hidden, Instant createdAt) {}
    public record EvidenceDto(Long id, String label, String url, String note, LocalDate collectedOn, Long submittedBy,
                              String submittedByUsername, Instant createdAt) {}
    public record ImpactDto(Long id, String category, BigDecimal value, String unit, String method, String source, LocalDate measuredOn,
                            String status, String statusLabel, String explanation, Long reportedBy, String reportedByUsername,
                            Long verifiedBy, Instant verifiedAt, List<Long> evidenceIds, Instant createdAt) {}
    public record ReviewDto(Long id, Long reviewerId, String reviewerUsername, String decision, String note, Instant createdAt) {}
}
