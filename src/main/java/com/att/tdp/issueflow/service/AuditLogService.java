package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.dto.response.AuditLogResponse;
import com.att.tdp.issueflow.entity.AuditLog;
import com.att.tdp.issueflow.entity.User;
import com.att.tdp.issueflow.entity.enums.ActorType;
import com.att.tdp.issueflow.entity.enums.AuditAction;
import com.att.tdp.issueflow.repository.AuditLogRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

// Central service for writing and querying audit log entries.
// All services that perform state-changing actions call log() rather than
// writing AuditLog rows directly — keeps audit logic in one place.
@Service
@Transactional
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    public AuditLogService(AuditLogRepository auditLogRepository, UserRepository userRepository) {
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
    }

    // performedBy is null when actorType = SYSTEM (scheduler-triggered actions)
    public void log(AuditAction action, String entityType, Long entityId,
                    User performedBy, ActorType actorType) {
        auditLogRepository.save(AuditLog.builder()
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .performedBy(performedBy)
                .actor(actorType)
                .build());
    }

    // Returns all logs, newest first. Filters are applied in-memory — simple and
    // reliable across both PostgreSQL and H2 without JPQL nullable-param edge cases.
    @Transactional(readOnly = true)
    public List<AuditLogResponse> getAuditLogs(String entityType, AuditAction action, Long actorId) {
        return auditLogRepository.findAll(Sort.by(Sort.Direction.DESC, "timestamp"))
                .stream()
                .filter(a -> entityType == null || a.getEntityType().equals(entityType))
                .filter(a -> action == null || a.getAction() == action)
                .filter(a -> actorId == null
                        || (a.getPerformedBy() != null && a.getPerformedBy().getId().equals(actorId)))
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    private AuditLogResponse toResponse(AuditLog log) {
        return AuditLogResponse.builder()
                .id(log.getId())
                .action(log.getAction())
                .entityType(log.getEntityType())
                .entityId(log.getEntityId())
                .performedBy(log.getPerformedBy() != null ? log.getPerformedBy().getId() : null)
                .actor(log.getActor())
                .timestamp(log.getTimestamp())
                .build();
    }
}
