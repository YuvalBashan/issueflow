package com.att.tdp.issueflow.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

// One entry per DEVELOPER in the project.
// openTicketCount = non-DONE, non-deleted tickets assigned to this user in the project.
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkloadResponse {

    private Long userId;
    private String username;
    private long openTicketCount;
}
