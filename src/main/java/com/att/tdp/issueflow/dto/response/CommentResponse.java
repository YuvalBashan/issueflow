package com.att.tdp.issueflow.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CommentResponse {

    private Long id;
    private Long ticketId;
    private Long authorId;
    private String content;
    private Instant createdAt;
    private Instant updatedAt;
    // Inline list of resolved @mention users — populated from CommentMention rows
    private List<MentionedUserSummary> mentionedUsers;

    // Nested DTO: only the fields the README specifies for a mentioned user
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class MentionedUserSummary {
        private Long id;
        private String username;
        private String fullName;
    }
}
