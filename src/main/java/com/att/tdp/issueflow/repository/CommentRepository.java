package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {

    // Used by GET /tickets/{ticketId}/comments — oldest first
    List<Comment> findByTicketIdOrderByCreatedAtAsc(Long ticketId);
}
