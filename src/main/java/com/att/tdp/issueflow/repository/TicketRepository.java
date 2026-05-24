package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.entity.Ticket;
import com.att.tdp.issueflow.entity.enums.TicketStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface TicketRepository extends JpaRepository<Ticket, Long> {

    // Filters soft-deleted tickets — used by all normal get/update operations
    Optional<Ticket> findByIdAndDeletedFalse(Long id);

    // Used by GET /tickets?projectId=X to list a project's active tickets
    List<Ticket> findByProjectIdAndDeletedFalse(Long projectId);

    // Used by auto-assignment to measure each developer's current workload in the project
    long countByAssigneeIdAndProjectIdAndStatusNotAndDeletedFalse(
            Long assigneeId, Long projectId, TicketStatus status);

    // Used by the escalation scheduler: tickets past their deadline that aren't done yet
    List<Ticket> findByDueDateBeforeAndStatusNotAndDeletedFalse(Instant dueDate, TicketStatus status);

    // Used by ADMIN-only GET /tickets/deleted?projectId=X
    List<Ticket> findByProjectIdAndDeletedTrue(Long projectId);
}
