package com.att.tdp.issueflow.entity.enums;
/**
 * Represents the lifecycle stage of a ticket.
 * Status may only move FORWARD: TODO → IN_PROGRESS → IN_REVIEW → DONE.
 * Backward transitions are not allowed, and a DONE ticket cannot be updated.
 */

public enum TicketStatus {
    TODO,
    IN_PROGRESS,
    IN_REVIEW,
    DONE
}
