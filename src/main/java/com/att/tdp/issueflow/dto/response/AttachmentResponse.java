package com.att.tdp.issueflow.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

// File content is NOT returned in this response — only metadata.
// The client uses the id to reference, download, or delete the attachment.
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AttachmentResponse {

    private Long id;
    private Long ticketId;
    private String filename;
    private String contentType;
    private Long fileSize;
    private Instant uploadedAt;
}
