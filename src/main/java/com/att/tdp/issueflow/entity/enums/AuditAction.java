package com.att.tdp.issueflow.entity.enums;
/**
 * Every state-changing operation in the system maps to one of these actions.
 * Each action produces one AuditLog row.
 * AUTO_ASSIGN is triggered by the SYSTEM scheduler — no user involved.
 * ESCALATE is triggered by the scheduler when a ticket's dueDate has passed.
 */

public enum AuditAction {
    CREATE,
    UPDATE,
    DELETE,
    RESTORE,
    ESCALATE,
    AUTO_ASSIGN,
    ASSIGN,
    EXPORT,
    IMPORT
}
