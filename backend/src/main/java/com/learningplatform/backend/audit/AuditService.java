package com.learningplatform.backend.audit;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

/**
 * Writes audit rows inside the caller's transaction, so an audited change and its audit row commit
 * or roll back together.
 */
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditEventRepository auditEventRepository;

    public void record(UUID actorId, String action, String entityType, UUID entityId, String detail) {
        AuditEvent event = new AuditEvent();
        event.setActorId(actorId);
        event.setAction(action);
        event.setEntityType(entityType);
        event.setEntityId(entityId);
        event.setDetail(detail);
        event.setCreatedAt(Instant.now());
        auditEventRepository.save(event);
    }
}
