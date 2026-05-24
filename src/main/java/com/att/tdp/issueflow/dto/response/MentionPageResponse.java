package com.att.tdp.issueflow.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

// Paginated response for GET /users/:userId/mentions
// Shape matches the README spec: { data, total, page }
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MentionPageResponse {

    private List<CommentResponse> data;
    private long total;
    private int page;
}
