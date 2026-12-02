package com.vibesphere.api.safety;

import com.vibesphere.api.audit.AuditLogRepository;
import com.vibesphere.api.auth.SessionService;
import com.vibesphere.api.security.Role;
import com.vibesphere.api.security.RoleService;
import com.vibesphere.api.user.AppUser;
import com.vibesphere.api.user.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Administration. Routes require ROLE_ADMIN (SecurityConfig); RoleService enforces who may change whom. */
@RestController
@RequestMapping("/admin")
public class AdminController {
    public record RoleRequest(@NotBlank @Pattern(regexp = "VIEWER|CONTRIBUTOR|RESEARCHER|MODERATOR|ADMIN|OWNER") String role) {}
    public record AuditDto(Long id, Long actorId, String action, String targetType, Long targetId, String detail, Instant createdAt) {}

    private final UserRepository users;
    private final RoleService roles;
    private final SessionService sessions;
    private final AuditLogRepository audit;

    public AdminController(UserRepository users, RoleService roles, SessionService sessions, AuditLogRepository audit) {
        this.users = users; this.roles = roles; this.sessions = sessions; this.audit = audit;
    }

    private AppUser me(Authentication a) {
        return users.findByEmailIgnoreCase(a.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in"));
    }

    @PutMapping("/users/{id}/role")
    public Map<String, Object> setRole(Authentication a, @PathVariable Long id, @Valid @RequestBody RoleRequest r) {
        roles.changeRole(me(a), id, Role.valueOf(r.role()));
        return Map.of("userId", id, "role", r.role());
    }

    /** Forces a user to sign in again everywhere (all access and refresh tokens stop working). */
    @PostMapping("/users/{id}/revoke-sessions")
    public Map<String, Object> revokeSessions(Authentication a, @PathVariable Long id) {
        AppUser actor = me(a);
        AppUser target = users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (!target.getId().equals(actor.getId()) && !actor.getRole().outranks(target.getRole())) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only act on users below your own role");
        sessions.revokeAllSessions(target, actor.getId(), "revoked by administrator");
        return Map.of("userId", id, "sessionsRevoked", true);
    }

    @GetMapping("/audit")
    public List<AuditDto> auditLog(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return audit.findAllByOrderByIdDesc(PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200)))
                .stream().map(x -> new AuditDto(x.getId(), x.getActorId(), x.getAction(), x.getTargetType(), x.getTargetId(), x.getDetail(), x.getCreatedAt())).toList();
    }
}
