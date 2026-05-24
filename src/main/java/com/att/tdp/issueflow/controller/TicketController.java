package com.att.tdp.issueflow.controller;

import com.att.tdp.issueflow.dto.request.CreateTicketRequest;
import com.att.tdp.issueflow.dto.request.UpdateTicketRequest;
import com.att.tdp.issueflow.dto.response.ImportResultResponse;
import com.att.tdp.issueflow.dto.response.TicketResponse;
import com.att.tdp.issueflow.service.TicketService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/tickets")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    // Returns 200 OK (not 201 Created) — per README spec
    @PostMapping
    public ResponseEntity<TicketResponse> createTicket(@Valid @RequestBody CreateTicketRequest request) {
        return ResponseEntity.ok(ticketService.createTicket(request, currentUsername()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TicketResponse> getTicket(@PathVariable Long id) {
        return ResponseEntity.ok(ticketService.getTicket(id));
    }

    @GetMapping
    public ResponseEntity<List<TicketResponse>> getAllTickets(@RequestParam Long projectId) {
        return ResponseEntity.ok(ticketService.getAllTickets(projectId));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> updateTicket(@PathVariable Long id,
                                              @Valid @RequestBody UpdateTicketRequest request) {
        ticketService.updateTicket(id, request, currentUsername());
        return ResponseEntity.ok().build();
    }

    // Returns 200 OK with empty body — per README spec (no 204 No Content)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTicket(@PathVariable Long id) {
        ticketService.deleteTicket(id, currentUsername());
        return ResponseEntity.ok().build();
    }

    // ADMIN-only — mirrors project restore; declared after /{id} routes to avoid ambiguity
    @PostMapping("/{id}/restore")
    public ResponseEntity<Void> restoreTicket(@PathVariable Long id) {
        ticketService.restoreTicket(id, currentUsername());
        return ResponseEntity.ok().build();
    }

    // Literal path segments take precedence over /{id}, so /deleted and /export are never mistaken for a ticket id
    @GetMapping("/deleted")
    public ResponseEntity<List<TicketResponse>> getDeletedTickets(@RequestParam Long projectId) {
        return ResponseEntity.ok(ticketService.getDeletedTickets(projectId, currentUsername()));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportTickets(@RequestParam Long projectId) {
        byte[] csv = ticketService.exportTickets(projectId, currentUsername());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"tickets.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportResultResponse> importTickets(
            @RequestParam("file") MultipartFile file,
            @RequestParam("projectId") Long projectId) {
        return ResponseEntity.ok(ticketService.importTickets(projectId, file, currentUsername()));
    }

    private String currentUsername() {
        return ((UserDetails) SecurityContextHolder.getContext()
                .getAuthentication().getPrincipal()).getUsername();
    }
}
