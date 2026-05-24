package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.entity.CommentMention;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CommentMentionRepository extends JpaRepository<CommentMention, Long> {

    // Used by toResponse() to build the mentionedUsers list on a comment
    List<CommentMention> findByComment_Id(Long commentId);

    // Called before re-processing mentions on comment update — wipes old rows
    void deleteByComment_Id(Long commentId);

    // Used by GET /users/{userId}/mentions — paginated, newest comment first
    Page<CommentMention> findByMentionedUser_Id(Long userId, Pageable pageable);
}
