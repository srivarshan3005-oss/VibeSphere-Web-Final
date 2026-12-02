package com.vibesphere.api.audit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes audit rows in their own transaction so a security event (e.g. refresh-token reuse) is kept even when the
 * calling request rolls back. Call it as the LAST step of an action so a recorded action really happened.
 */
@Service
public class AuditService {
    private final AuditLogRepository repo;

    public AuditService(AuditLogRepository repo) { this.repo = repo; }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(Long actorId, String action, String targetType, Long targetId, String detail) {
        repo.save(new AuditLog(actorId, action, targetType, targetId, detail));
    }
}
