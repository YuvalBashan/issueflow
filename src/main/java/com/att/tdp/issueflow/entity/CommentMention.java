package com.att.tdp.issueflow.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * Join entity representing a single @mention inside a comment.
 * One row per (comment, mentionedUser) pair.
 *
 * The unique constraint prevents duplicates if the same @username
 * appears more than once in the same comment body.
 *
 * On comment update, the service diffs the old and new mention sets:
 * newly added usernames → INSERT new rows, removed usernames → DELETE old rows.
 * Username matching is case-insensitive.
 */
@Entity
@Table(
        name = "comment_mentions",
        uniqueConstraints = @UniqueConstraint(columnNames = {"comment_id", "mentioned_user_id"})
)
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CommentMention extends BaseEntity {

    @ManyToOne(optional = false)
    @JoinColumn(name = "comment_id")
    private Comment comment;

    @ManyToOne(optional = false)
    @JoinColumn(name = "mentioned_user_id")
    private User mentionedUser;
}