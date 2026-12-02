package com.vibesphere.api.notify;

import com.vibesphere.api.user.AppUser;
import com.vibesphere.api.user.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

/** Creates notifications from real events and serves them only for resources the recipient can still access. */
@Service
@Transactional
public class NotificationService {
    static final int MAX_PAGE = 50;
    static final int UNREAD_SCAN = 200;

    public record NotificationDto(Long id, String type, String text, String link, Long actorId, String actorUsername, Instant createdAt, boolean read) {}

    private final NotificationRepository repo;
    private final UserRepository users;
    private final List<NotificationScopeAccess> accessors;

    public NotificationService(NotificationRepository repo, UserRepository users, List<NotificationScopeAccess> accessors) {
        this.repo = repo; this.users = users; this.accessors = accessors;
    }

    /** Records an event for a recipient. No-op for yourself or a missing recipient. Unknown types and scopes are programming errors. */
    public void notify(Long recipientId, Long actorId, String type, String scopeType, Long scopeId, String targetType, Long targetId) {
        if (!NotificationRules.isKnownType(type)) throw new IllegalArgumentException("Unknown notification type " + type);
        if (!NotificationRules.isKnownScope(scopeType)) throw new IllegalArgumentException("Unknown notification scope " + scopeType);
        if (!NotificationRules.shouldNotify(recipientId, actorId)) return;
        Notification n = new Notification();
        n.userId = recipientId; n.actorId = actorId; n.type = type; n.scopeType = scopeType; n.scopeId = scopeId;
        n.targetType = targetType; n.targetId = targetId;
        repo.save(n);
    }

    private boolean visible(Notification n, Long userId) {
        if ("SYSTEM".equals(n.scopeType)) return true;
        return accessors.stream().filter(a -> a.supports(n.scopeType)).findFirst()
                .map(a -> a.canView(n.scopeType, n.scopeId, userId)).orElse(false);
    }

    private NotificationDto dto(Notification n) {
        String actor = n.actorId == null ? null : users.findById(n.actorId).map(AppUser::getUsername).orElse(null);
        return new NotificationDto(n.id, n.type, NotificationRules.text(n.type, actor), NotificationRules.link(n.scopeType, n.scopeId),
                n.actorId, actor, n.createdAt, n.readAt != null);
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> list(Long userId, int page, int size) {
        int s = Math.max(1, Math.min(MAX_PAGE, size));
        return repo.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(Math.max(0, page), s)).stream()
                .filter(n -> visible(n, userId)).map(this::dto).toList();
    }

    /** Counts only notifications the user can still see, among the most recent unread ones. */
    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return repo.findUnread(userId, PageRequest.of(0, UNREAD_SCAN)).stream().filter(n -> visible(n, userId)).count();
    }

    public void markRead(Long userId, Long id) {
        Notification n = repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        if (!n.userId.equals(userId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found");
        if (n.readAt == null) { n.readAt = Instant.now(); repo.save(n); }
    }

    public int markAllRead(Long userId) { return repo.markAllRead(userId, Instant.now()); }
}
