package com.att.tdp.issueflow.exception;

import com.att.tdp.issueflow.entity.enums.TicketStatus;

// Thrown when a ticket update tries to move status backward (or skip a step).
// Extends BusinessRuleException so the global handler returns 400 Bad Request.
public class InvalidStatusTransitionException extends BusinessRuleException {

    public InvalidStatusTransitionException(TicketStatus from, TicketStatus to) {
        super("Invalid status transition: " + from + " -> " + to + " (status can only move forward)");
    }
}
