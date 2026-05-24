package com.att.tdp.issueflow.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

// Result of POST /tickets/import — tells the caller how many rows succeeded and which failed
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CsvImportResult {

    private int created;
    private int failed;
    // Human-readable error description per failed row (e.g. "Row 3: unknown projectId 99")
    private List<String> errors;
}
