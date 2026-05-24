package com.att.tdp.issueflow.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// Body for POST /tickets/:ticketId/dependencies
// "blockedBy" names match the README spec exactly — the value is the blocker ticket's ID
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AddDependencyRequest {

    @NotNull
    private Long blockedBy;
}
