package com.vibesphere.api.security;

import com.vibesphere.api.audit.AuditService;
import com.vibesphere.api.user.AppUser;
import com.vibesphere.api.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Role assignment rules. The very first OWNER comes from the BOOTSTRAP_OWNER_EMAIL environment variable (no default),
 * never from a request body. After that only an OWNER can create OWNER/ADMIN; an ADMIN can manage roles strictly below ADMIN.
 */
@Service
public class RoleService implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(RoleService.class);

    private final UserRepository users;
    private final AuditService audit;
    private final String bootstrapOwnerEmail;

    public RoleService(UserRepository users, AuditService audit, @Value("${app.bootstrap.owner-email:}") String bootstrapOwnerEmail) {
        this.users = users; this.audit = audit; this.bootstrapOwnerEmail = bootstrapOwnerEmail == null ? "" : bootstrapOwnerEmail.trim();
    }

    /** Role for a brand-new account: OWNER only if it is the bootstrap address and no owner exists yet. */
    public Role initialRoleFor(String email) {
        if (!bootstrapOwnerEmail.isEmpty() && bootstrapOwnerEmail.equalsIgnoreCase(email) && !users.existsByRole(Role.OWNER.name())) return Role.OWNER;
        return Role.CONTRIBUTOR;
    }

    /** At startup: if the bootstrap account already exists and there is no owner, promote it. */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (bootstrapOwnerEmail.isEmpty() || users.existsByRole(Role.OWNER.name())) return;
        users.findByEmailIgnoreCase(bootstrapOwnerEmail).ifPresent(u -> {
            u.setRole(Role.OWNER);
            users.save(u);
            audit.record(null, "OWNER_BOOTSTRAPPED", "USER", u.getId(), "via BOOTSTRAP_OWNER_EMAIL");
            log.info("Bootstrap owner promoted (user id {})", u.getId());
        });
    }

    @Transactional
    public void changeRole(AppUser actor, Long targetId, Role newRole) {
        Role actorRole = actor.getRole();
        if (!actorRole.atLeast(Role.ADMIN)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator access required");
        AppUser target = users.findById(targetId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (target.getId().equals(actor.getId())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot change your own role");
        Role current = target.getRole();
        if (actorRole != Role.OWNER && (!actorRole.outranks(current) || !actorRole.outranks(newRole))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only an owner can grant or change roles at or above your own");
        }
        if (current == Role.OWNER && newRole != Role.OWNER && users.countByRole(Role.OWNER.name()) <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "At least one owner must remain");
        }
        if (current == newRole) return;
        target.setRole(newRole);
        users.save(target);
        audit.record(actor.getId(), "ROLE_CHANGED", "USER", target.getId(), current + " -> " + newRole);
    }
}
