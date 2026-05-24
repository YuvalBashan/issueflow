package com.att.tdp.issueflow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

/**
 * A file attached to a ticket (e.g. screenshot, log, design asset).
 *
 * Constraints enforced in the service layer (not DB level):
 * - Max file size: 10 MB
 * - Allowed content types: image/png, image/jpeg, application/pdf, text/plain
 *
 * data is stored as binary in the DB (bytea in PostgreSQL / BLOB in H2).
 * In a production system files would live in S3 and only the URL stored here,
 * but for homework scope DB storage keeps the setup self-contained.
 */
@Entity
@Table(name = "attachments")
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Attachment extends BaseEntity {

    @ManyToOne(optional = false)
    @JoinColumn(name = "ticket_id")
    private Ticket ticket;

    @Column(nullable = false)
    private String filename;

    // Validated against allowed types: image/png, image/jpeg, application/pdf, text/plain
    @Column(nullable = false)
    private String contentType;

    @Column(nullable = false)
    private Long fileSize;

    // byte[] without @Lob maps to VARBINARY → bytea in PostgreSQL, BINARY in H2.
    // @Lob in Hibernate 6 maps to OID (a bigint reference), which is wrong here.
    @Column(nullable = false)
    private byte[] data;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant uploadedAt;
}