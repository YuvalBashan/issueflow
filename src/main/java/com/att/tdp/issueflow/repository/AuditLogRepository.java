package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    // Used by GET /audit-logs?entityType=X&entityId=Y to fetch history for a specific object
    List<AuditLog> findByEntityTypeAndEntityId(String entityType, Long entityId);
}
