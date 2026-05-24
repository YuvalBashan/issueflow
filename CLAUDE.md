# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

```bash
# Start the database (required before running the app)
docker compose up -d

# Build (skipping tests)
./mvnw clean package -DskipTests

# Run the app
./mvnw spring-boot:run

# Run all tests (uses H2 in-memory, no Docker needed)
./mvnw test

# Run a single test class
./mvnw test -Dtest=TicketServiceTest

# Run a single test method
./mvnw test -Dtest=TicketServiceTest#createTicket_shouldAutoAssign
```

## Architecture

Base package: `com.att.tdp.issueflow`

Target package layout (clean architecture):
```
entity/       – JPA entities (one file per domain object)
repository/   – Spring Data JPA interfaces, one per entity
service/      – Business logic; each service owns one domain
controller/   – REST controllers, one per resource
dto/          – Request and response POJOs (no JPA annotations here)
exception/    – Custom exceptions + @ControllerAdvice global handler
```

## Domain Model

**Enums**: `UserRole` (DEVELOPER, ADMIN), `TicketStatus` (TODO, IN_PROGRESS, DONE), `TicketPriority` (LOW, MEDIUM, HIGH, CRITICAL), `TicketType` (BUG, FEATURE, TASK).

**Soft delete**: `Project` and `Ticket` carry a `deleted` boolean. Standard queries filter `deleted = false`; deleted records are only surfaced through dedicated `/deleted` endpoints and can only be restored by ADMIN users.

**Audit log**: Every state-changing action (CREATE, UPDATE, DELETE, RESTORE, ESCALATE, ASSIGN) must produce an `AuditLog` row. The `actor` field distinguishes `USER`-initiated actions from `SYSTEM` actions (scheduler).

**Auto-escalation**: `@Scheduled` task runs periodically, finds tickets whose `dueDate` is in the past and `status != DONE`, bumps `priority` one level, writes an `AuditLog` row with `actor = SYSTEM`.

**Auto-assignment**: When a ticket is created without an explicit `assigneeId`, pick the DEVELOPER in the same project who has the fewest open (non-DONE, non-deleted) tickets.

**@Mentions**: When a comment is saved or updated, scan `content` for `@username` tokens, resolve each to a real `User`, and persist a `CommentMention` join row per match. Unresolved usernames are silently skipped.

## Key Non-Standard API Conventions (from README)

These deviate from pure REST and must be followed exactly:

- User update: `POST /users/update/:userId` (not PATCH)
- All success responses use `200 OK` (no 201 for creation)
- CSV export: `GET /tickets/export?projectId=:projectId` — returns `text/csv`
- CSV import: `POST /tickets/import` — multipart form, fields `file` + `projectId`; returns `{ created, failed, errors }`
- Attachment upload: `POST /tickets/:ticketId/attachments` — multipart form, field `file`
- Mentions: `GET /users/:userId/mentions?page=&pageSize=` — returns `{ data, total, page }`
- Workload: `GET /projects/:projectId/workload` — returns list of `{ userId, username, openTicketCount }`

## Infrastructure

- **Runtime DB**: PostgreSQL via `docker compose up -d` — credentials `issueflow/issueflow`, port 5432.
- **Test DB**: H2 in-memory (`jdbc:h2:mem:db;MODE=PostgreSQL`), configured in `src/test/resources/application.yaml`. No Docker required for tests.
- **Schema**: `src/main/resources/schema.sql` runs on every startup (`spring.sql.init.mode=always`). Replace the placeholder `task` table DDL with the real schema. Keep H2-compatible DDL so integration tests can use the same file (or maintain a separate test schema).
- **File uploads**: max 10 MB, configured in both `application.yaml` files. Attachment binary data may be stored as `bytea` in PostgreSQL / `BINARY LARGE OBJECT` in H2.
- **Scheduling**: Enable with `@EnableScheduling` on the main application class or a config class.
