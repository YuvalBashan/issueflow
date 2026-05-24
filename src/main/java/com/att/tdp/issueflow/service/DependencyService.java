package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.dto.request.AddDependencyRequest;
import com.att.tdp.issueflow.dto.response.DependencyResponse;
import com.att.tdp.issueflow.entity.Dependency;
import com.att.tdp.issueflow.entity.Ticket;
import com.att.tdp.issueflow.entity.User;
import com.att.tdp.issueflow.entity.enums.ActorType;
import com.att.tdp.issueflow.entity.enums.AuditAction;
import com.att.tdp.issueflow.exception.BusinessRuleException;
import com.att.tdp.issueflow.exception.ResourceNotFoundException;
import com.att.tdp.issueflow.repository.DependencyRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
public class DependencyService {

    private final DependencyRepository dependencyRepository;
    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    public DependencyService(DependencyRepository dependencyRepository,
                             TicketRepository ticketRepository,
                             UserRepository userRepository,
                             AuditLogService auditLogService) {
        this.dependencyRepository = dependencyRepository;
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    public DependencyResponse addDependency(Long ticketId, AddDependencyRequest request,
                                            String authenticatedUsername) {
        User actor = loadUser(authenticatedUsername);
        Long blockedById = request.getBlockedBy();

        if (ticketId.equals(blockedById)) {
            throw new BusinessRuleException("A ticket cannot block itself");
        }

        Ticket ticket = loadTicket(ticketId);
        Ticket blocker = loadTicket(blockedById);

        if (!ticket.getProject().getId().equals(blocker.getProject().getId())) {
            throw new BusinessRuleException("Both tickets must belong to the same project");
        }

        if (dependencyRepository.existsByBlockedTicket_IdAndBlockerTicket_Id(ticketId, blockedById)) {
            throw new BusinessRuleException("This dependency already exists");
        }

        dependencyRepository.save(Dependency.builder()
                .blockedTicket(ticket)
                .blockerTicket(blocker)
                .build());

        auditLogService.log(AuditAction.ASSIGN, "TICKET", ticketId, actor, ActorType.USER);
        return toResponse(blocker);
    }

    @Transactional(readOnly = true)
    public List<DependencyResponse> getDependencies(Long ticketId) {
        loadTicket(ticketId);
        return dependencyRepository.findByBlockedTicket_Id(ticketId)
                .stream()
                .map(d -> toResponse(d.getBlockerTicket()))
                .collect(Collectors.toList());
    }

    public void removeDependency(Long ticketId, Long blockerId, String authenticatedUsername) {
        User actor = loadUser(authenticatedUsername);

        if (!dependencyRepository.existsByBlockedTicket_IdAndBlockerTicket_Id(ticketId, blockerId)) {
            throw new ResourceNotFoundException("Dependency not found");
        }

        dependencyRepository.deleteByBlockedTicket_IdAndBlockerTicket_Id(ticketId, blockerId);
        auditLogService.log(AuditAction.DELETE, "TICKET", ticketId, actor, ActorType.USER);
    }

    // --- helpers ---

    private User loadUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }

    private Ticket loadTicket(Long id) {
        return ticketRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + id));
    }

    private DependencyResponse toResponse(Ticket blocker) {
        return DependencyResponse.builder()
                .id(blocker.getId())
                .title(blocker.getTitle())
                .status(blocker.getStatus())
                .build();
    }
}
