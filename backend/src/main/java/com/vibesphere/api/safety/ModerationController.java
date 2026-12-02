package com.vibesphere.api.safety;

import com.vibesphere.api.user.AppUser;
import com.vibesphere.api.user.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

/** Moderator queue. Routes require ROLE_MODERATOR (SecurityConfig) and ModerationService re-checks the role. */
@RestController
@RequestMapping("/moderation")
public class ModerationController {
    public record ReportDto(Long id, Long reporterId, String reporterUsername, String targetType, Long targetId, String reason,
                            String details, String status, Instant createdAt, Long reviewedBy, Instant reviewedAt,
                            String resolution, String resolutionNote) {
        static ReportDto from(Report r) {
            return new ReportDto(r.getId(), r.getReporter().getId(), r.getReporter().getUsername(), r.getTargetType(), r.getTargetId(),
                    r.getReason(), r.getDetails(), r.getStatus(), r.getCreatedAt(), r.getReviewedBy(), r.getReviewedAt(), r.getResolution(), r.getResolutionNote());
        }
    }

    public record ResolveRequest(@NotBlank @Pattern(regexp = "DISMISS|REMOVE_CONTENT|DEACTIVATE_USER") String decision, @Size(max = 1000) String note) {}

    private final ReportRepository reports;
    private final ModerationService moderation;
    private final UserRepository users;

    public ModerationController(ReportRepository reports, ModerationService moderation, UserRepository users) {
        this.reports = reports; this.moderation = moderation; this.users = users;
    }

    @GetMapping("/reports")
    public List<ReportDto> list(@RequestParam(required = false) @Pattern(regexp = "OPEN|RESOLVED|DISMISSED") String status,
                                @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.ASC, "createdAt").and(Sort.by("id")));
        var found = status == null ? reports.findAllBy(pageable) : reports.findByStatus(status, pageable);
        return found.stream().map(ReportDto::from).toList();
    }

    @GetMapping("/reports/{id}")
    public ReportDto get(@PathVariable Long id) {
        return reports.findById(id).map(ReportDto::from).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Report not found"));
    }

    @PostMapping("/reports/{id}/resolve")
    public ReportDto resolve(Authentication a, @PathVariable Long id, @Valid @RequestBody ResolveRequest r) {
        AppUser me = users.findByEmailIgnoreCase(a.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in"));
        return ReportDto.from(moderation.resolve(me, id, r.decision(), r.note()));
    }
}
