package com.att.tdp.issueflow.dto.response;

import com.att.tdp.issueflow.entity.enums.TicketStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

// Represents a single blocker ticket in the dependency list.
// Fields match the README spec: id/title/status of the BLOCKER ticket,
// not the Dependency entity's own ID.
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DependencyResponse {

    private Long id;
    private String title;
    private TicketStatus status;
}
