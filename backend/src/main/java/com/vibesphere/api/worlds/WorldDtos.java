package com.vibesphere.api.worlds;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;

/** Request and response shapes for the Possibility Worlds API. */
public final class WorldDtos {
    private WorldDtos() {}

    public static final String VISIBILITY = "^(PRIVATE|SHARED|PUBLIC)$";
    public static final String ITEM_KIND = "^(ASSUMPTION|CONSTRAINT|RISK|UNCERTAINTY|OPPORTUNITY)$";
    public static final String MEMBER_ROLE = "^(VIEWER|EDITOR)$";

    public record WorldRequest(
            @NotBlank @Size(min = 1, max = 160) String title,
            @Size(max = 4000) String description,
            @Pattern(regexp = VISIBILITY, message = "must be PRIVATE, SHARED or PUBLIC") String visibility) {}

    public record WorldSummary(Long id, String title, String description, String visibility, int version,
                               Long ownerId, String ownerName, Instant createdAt, Instant updatedAt, String myAccess) {}

    public record ItemRequest(
            @Pattern(regexp = ITEM_KIND, message = "must be ASSUMPTION, CONSTRAINT, RISK, UNCERTAINTY or OPPORTUNITY") String kind,
            @NotBlank @Size(max = 200) String title,
            @Size(max = 2000) String detail,
            @DecimalMin("0.0") @DecimalMax("1.0") Double probability,
            @Min(1) @Max(5) Integer impact) {}

    public record ItemDto(Long id, Long worldId, String kind, String title, String detail,
                          Double probability, Integer impact, Double riskScore, Long createdBy, Instant createdAt) {}

    public record ScenarioRequest(
            @NotBlank @Size(max = 120) String name,
            @Size(max = 2000) String description,
            Long parentId,
            @NotNull @Size(max = 200000) String modelJson) {}

    public record ScenarioDto(Long id, Long worldId, Long parentId, String name, String description,
                              String modelJson, int version, Long createdBy, Instant createdAt, Instant updatedAt) {}

    public record EvidenceRequest(
            @NotBlank @Size(max = 200) String label,
            @Pattern(regexp = "^(https?://\\S{1,2040})?$", message = "must be an http(s) URL") String sourceUrl,
            @Size(max = 2000) String note,
            Long itemId,
            Long scenarioId) {}

    public record EvidenceDto(Long id, Long worldId, Long itemId, Long scenarioId, String label,
                              String sourceUrl, String note, Long createdBy, Instant createdAt) {}

    public record MemberRequest(@NotNull Long userId, @Pattern(regexp = MEMBER_ROLE) String role) {}

    public record MemberDto(Long userId, String username, String displayName, String role) {}

    public record VersionDto(int version, Long scenarioId, Long actorId, Instant createdAt, String snapshot) {}

    public record WorldDetail(WorldSummary world, List<ScenarioDto> scenarios, List<ItemDto> items,
                              List<EvidenceDto> evidence, List<MemberDto> members) {}

    public record CompareResult(List<ScenarioDto> scenarios, String note) {}
}
