package com.vibesphere.api.safety;

import com.vibesphere.api.audit.AuditService;
import com.vibesphere.api.auth.SessionService;
import com.vibesphere.api.comment.Comment;
import com.vibesphere.api.comment.CommentRepository;
import com.vibesphere.api.post.LikeRepository;
import com.vibesphere.api.post.Post;
import com.vibesphere.api.post.PostRepository;
import com.vibesphere.api.security.Role;
import com.vibesphere.api.user.AppUser;
import com.vibesphere.api.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

/** Resolves one report: dismiss it, remove the reported content, or deactivate the reported user. Every action is audited. */
@Service
public class ModerationService {
    private final ReportRepository reports;
    private final PostRepository posts;
    private final CommentRepository comments;
    private final LikeRepository likes;
    private final UserRepository users;
    private final SessionService sessions;
    private final AuditService audit;

    /** Product-area handlers for other target types. Setter-injected and optional so existing wiring and tests are unchanged. */
    private List<ContentHider> hiders = List.of();

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setHiders(List<ContentHider> hiders) { this.hiders = hiders == null ? List.of() : hiders; }

    public ModerationService(ReportRepository reports, PostRepository posts, CommentRepository comments, LikeRepository likes,
                             UserRepository users, SessionService sessions, AuditService audit) {
        this.reports = reports; this.posts = posts; this.comments = comments; this.likes = likes;
        this.users = users; this.sessions = sessions; this.audit = audit;
    }

    @Transactional
    public Report resolve(AppUser moderator, Long reportId, String decision, String note) {
        if (!moderator.getRole().atLeast(Role.MODERATOR)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Moderator access required");
        Report r = reports.findById(reportId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Report not found"));
        if (!"OPEN".equals(r.getStatus())) throw new ResponseStatusException(HttpStatus.CONFLICT, "This report was already resolved");
        String status = "DISMISSED";
        switch (decision) {
            case "DISMISS" -> { }
            case "REMOVE_CONTENT" -> { removeContent(moderator, r); status = "RESOLVED"; }
            case "DEACTIVATE_USER" -> { deactivate(moderator, r); status = "RESOLVED"; }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown decision");
        }
        r.resolve(status, decision, moderator.getId(), Instant.now(), note == null ? null : note.trim());
        reports.save(r);
        audit.record(moderator.getId(), "REPORT_" + decision, "REPORT", r.getId(), r.getTargetType() + ":" + r.getTargetId());
        return r;
    }

    private void removeContent(AppUser moderator, Report r) {
        switch (r.getTargetType()) {
            case "POST" -> {
                Post p = posts.findWithUserById(r.getTargetId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "The reported post no longer exists"));
                likes.deleteByPostId(p.getId());
                comments.deleteByPostId(p.getId());
                posts.delete(p);
            }
            case "COMMENT" -> {
                Comment c = comments.findById(r.getTargetId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "The reported comment no longer exists"));
                comments.deleteByParentId(c.getId());
                comments.delete(c);
            }
            default -> {
                ContentHider hider = hiders.stream().filter(h -> h.supports(r.getTargetType())).findFirst()
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "This kind of content cannot be removed through a report"));
                hider.hide(r.getTargetType(), r.getTargetId(), moderator.getId());
            }
        }
    }

    private void deactivate(AppUser moderator, Report r) {
        if (!"USER".equals(r.getTargetType())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only a reported user can be deactivated");
        AppUser target = users.findById(r.getTargetId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "The reported user no longer exists"));
        if (target.getId().equals(moderator.getId())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot deactivate yourself");
        if (!moderator.getRole().outranks(target.getRole())) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only deactivate users below your own role");
        target.setActive(false);
        users.save(target);
        sessions.revokeAllSessions(target, moderator.getId(), "account deactivated by moderation");
    }
}
