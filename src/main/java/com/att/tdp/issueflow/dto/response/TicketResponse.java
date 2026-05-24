package com.att.tdp.issueflow.dto.response;

import com.att.tdp.issueflow.entity.enums.TicketPriority;
import com.att.tdp.issueflow.entity.enums.TicketStatus;
import com.att.tdp.issueflow.entity.enums.TicketType;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TicketResponse {

    private Long id;
    private String title;
    private String description;
    private TicketStatus status;
    private TicketPriority priority;
    private TicketType type;
    private Long projectId;
    private Long assigneeId;
    private Instant dueDate;
    // Computed at response time: dueDate is past AND status != DONE — not stored in the DB
    // @JsonProperty forces Jackson to use "isOverdue" as the key.
    // Without it, Lombok's isOverdue() getter causes Jackson to strip the "is" prefix and emit "overdue".
    @JsonProperty("isOverdue")
    private boolean isOverdue;
}
