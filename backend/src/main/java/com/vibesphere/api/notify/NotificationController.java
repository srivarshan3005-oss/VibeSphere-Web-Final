package com.vibesphere.api.notify;

import com.vibesphere.api.notify.NotificationService.NotificationDto;
import com.vibesphere.api.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/** /api/notifications. Marking as read is allowed for every signed-in user (it changes only their own rows). */
@RestController
@RequestMapping("/notifications")
public class NotificationController {
    private final NotificationService svc;
    private final UserRepository users;

    public NotificationController(NotificationService svc, UserRepository users) { this.svc = svc; this.users = users; }

    private Long me(Authentication a) {
        if (a == null || !a.isAuthenticated()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return users.findByEmailIgnoreCase(a.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)).getId();
    }

    @GetMapping
    public List<NotificationDto> list(Authentication a, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) { return svc.list(me(a), page, size); }
    @GetMapping("/unread-count")
    public Map<String, Long> unread(Authentication a) { return Map.of("count", svc.unreadCount(me(a))); }
    @PostMapping("/{id}/read") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(Authentication a, @PathVariable Long id) { svc.markRead(me(a), id); }
    @PostMapping("/read-all") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void readAll(Authentication a) { svc.markAllRead(me(a)); }
}
