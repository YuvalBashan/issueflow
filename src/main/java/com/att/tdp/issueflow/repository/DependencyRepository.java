package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.entity.Dependency;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DependencyRepository extends JpaRepository<Dependency, Long> {

    // Used by GET /tickets/{ticketId}/dependencies to list all blockers
    List<Dependency> findByBlockedTicket_Id(Long ticketId);

    // Used by TicketService to guard the DONE transition
    boolean existsByBlockedTicket_IdAndBlockerTicket_StatusNot(
            Long ticketId, com.att.tdp.issueflow.entity.enums.TicketStatus status);

    // Used to check for duplicates before adding a dependency
    boolean existsByBlockedTicket_IdAndBlockerTicket_Id(Long ticketId, Long blockerTicketId);

    // Used by DELETE /tickets/{ticketId}/dependencies/{blockerId}
    void deleteByBlockedTicket_IdAndBlockerTicket_Id(Long ticketId, Long blockerTicketId);
}
