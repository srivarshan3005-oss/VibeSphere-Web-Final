package com.vibesphere.api.life;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Request and response shapes for the Life Branch API. Entities are never serialised directly. */
public final class LifeDtos {
    private LifeDtos() {}

    // ---- requests ----
    public record JourneyRequest(@NotBlank @Size(max = 160) String title, @Size(max = 4000) String description,
                                 @Pattern(regexp = "PRIVATE|SHARED|PUBLIC") String visibility,
                                 @Pattern(regexp = "ACTIVE|ARCHIVED") String status) {}

    public record MemberRequest(@NotBlank @Pattern(regexp = "VIEWER|EDITOR") String role) {}

    public record BranchRequest(Long parentId, @Pattern(regexp = "ACTUAL|ALTERNATIVE|FUTURE") String kind,
                                @NotBlank @Size(max = 160) String title, @Size(max = 4000) String description) {}

    public record GoalRequest(Long branchId,
                              @Pattern(regexp = "CAREER|HEALTH|LEARNING|FINANCE|RELATIONSHIPS|CREATIVE|OTHER") String category,
                              @NotBlank @Size(max = 160) String title, @Size(max = 2000) String description,
                              @Pattern(regexp = "OPEN|ACHIEVED|DROPPED") String status,
                              @Min(0) @Max(100) Integer progress, LocalDate targetDate) {}

    public record MilestoneRequest(Long goalId, Long branchId, @NotBlank @Size(max = 160) String title,
                                   LocalDate dueDate, Boolean completed) {}

    public record DecisionRequest(Long branchId, @NotBlank @Size(max = 160) String title, @Size(max = 2000) String context,
                                  @Size(max = 500) String chosenOption, LocalDate decidedOn) {}

    public record HabitRequest(@NotBlank @Size(max = 160) String title, @Pattern(regexp = "DAILY|WEEKLY") String cadence) {}

    public record CheckinRequest(LocalDate day) {}

    public record ReflectionRequest(@Pattern(regexp = "REFLECTION|JOURNAL") String kind,
                                    @NotBlank @Size(max = 8000) String body, @Size(max = 2048) String attachmentUrl,
                                    Boolean sharedWithMembers) {}

    // ---- responses ----
    public record JourneySummary(Long id, String title, String description, String visibility, String status,
                                 Long ownerId, String myAccess, Instant createdAt, Instant updatedAt) {}

    public record BranchDto(Long id, Long parentId, String kind, String title, String description) {}
    public record GoalDto(Long id, Long branchId, String category, String title, String description, String status,
                          int progress, LocalDate targetDate) {}
    public record MilestoneDto(Long id, Long goalId, Long branchId, String title, LocalDate dueDate, boolean completed) {}
    public record DecisionDto(Long id, Long branchId, String title, String context, String chosenOption, LocalDate decidedOn) {}
    public record HabitDto(Long id, String title, String cadence, int currentStreak, int checkinsLast30Days) {}
    public record ReflectionDto(Long id, Long authorId, String kind, String body, String attachmentUrl,
                                boolean sharedWithMembers, Instant createdAt) {}
    public record MemberDto(Long userId, String role) {}
    public record ActivityDto(Long id, Long actorId, String action, String detail, Instant createdAt) {}

    public record JourneyDetail(JourneySummary journey, int overallProgress, List<BranchDto> branches, List<GoalDto> goals,
                                List<MilestoneDto> milestones, List<DecisionDto> decisions, List<HabitDto> habits,
                                List<ReflectionDto> reflections, List<MemberDto> members) {}

    public record TimelineEvent(String type, Long id, String title, LocalDate date) {}

    public record BranchStats(Long branchId, String title, String kind, int goals, int goalsAchieved, int averageProgress,
                              int milestones, int milestonesCompleted, int decisions) {}
    public record BranchComparison(BranchStats a, BranchStats b) {}

    public record Dashboard(int journeys, int openGoals, int achievedGoals, List<MilestoneDto> upcomingMilestones) {}
}
