package com.att.tdp.issueflow.controller;

import com.att.tdp.issueflow.dto.response.AuditLogResponse;
import com.att.tdp.issueflow.entity.enums.AuditAction;
import com.att.tdp.issueflow.exception.BusinessRuleException;
import com.att.tdp.issueflow.service.AuditLogService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/audit-logs")
public class AuditLogController {

    private final AuditLogService auditLogService;

    public AuditLogController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    // GET /audit-logs
    // Optional query params (all combinable):
    //   ?entityType=TICKET|PROJECT|COMMENT
    //   ?action=CREATE|UPDATE|DELETE|RESTORE|ESCALATE|AUTO_ASSIGN
    //   ?actorId=<userId>
    @GetMapping
    public ResponseEntity<List<AuditLogResponse>> getAuditLogs(
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) Long actorId) {

        AuditAction auditAction = null;
        if (action != null) {
            try {
                auditAction = AuditAction.valueOf(action.toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new BusinessRuleException("Invalid action value: " + action
                        + ". Valid values: CREATE, UPDATE, DELETE, RESTORE, ESCALATE, AUTO_ASSIGN");
            }
        }

        return ResponseEntity.ok(auditLogService.getAuditLogs(entityType, auditAction, actorId));
    }
}
