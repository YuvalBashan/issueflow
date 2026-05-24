package com.att.tdp.issueflow.entity.enums;

// Ordered LOW → MEDIUM → HIGH → CRITICAL so ordinal() reflects escalation order.
// next() returns the next higher priority, or stays at CRITICAL if already at max.
public enum TicketPriority {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL;

    public TicketPriority next() {
        TicketPriority[] values = values();
        int nextIndex = ordinal() + 1;
        return nextIndex < values.length ? values[nextIndex] : this;
    }
}
