package com.att.tdp.issueflow.dto.response;

import com.att.tdp.issueflow.entity.enums.ActorType;
import com.att.tdp.issueflow.entity.enums.AuditAction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLogResponse {

    private Long id;
    private AuditAction action;
    private String entityType;
    private Long entityId;
    // Nullable — SYSTEM-actor entries have no user
    private Long performedBy;
    private ActorType actor;
    private Instant timestamp;
}
