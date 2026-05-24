# 4.5 AI & Agents

During this assignment, I used AI tools to support development, debugging, testing, and understanding of the IssueFlow backend system.

## Models Used

- **Claude Haiku** – used for short tasks such as generating edge-case lists, quick checks, and small implementation suggestions.
- **Claude Sonnet 4.6** – used for more complex coding tasks, architecture discussions, debugging, feature implementation, and larger refactoring tasks.
- **ChatGPT (GPT-5.5 Thinking)** – used mainly for Hebrew explanations, understanding Spring Boot concepts, debugging help, API reasoning, and preparing prompts for Claude Code.

## How AI Was Used

AI was used as an assistant during the development process, but all generated code was reviewed, tested, and understood before being included in the project.

Main use cases included:

- Understanding the requirements document.
- Breaking the assignment into implementation sections.
- Designing backend architecture and clean package structure.
- Writing and refining prompts for Claude Code.
- Debugging Spring Boot, PostgreSQL, Docker, JWT authentication, multipart uploads, and Postman issues.
- Creating Postman test flows and edge-case scenarios.
- Explaining backend concepts
- Identifying missing features and missing test coverage.
- Understanding business logic and constraints before implementation.

## Important Note

Although AI tools were used during development, I am fully responsible for the submitted code.  
All implementations were reviewed, tested manually, and understood before submission.

---

# Selected Prompts

## Main System Initialization Prompt

```text
You are helping me build a complete Spring Boot backend called IssueFlow — a ticket management system (like Jira) for an AT&T job interview homework assignment. I have an interview about this code afterward, so it's critical that I understand everything.

IMPORTANT RULES — follow these strictly:
1. Before writing or editing ANY file, show me what you plan to do and wait for my approval.
2. Add clear, educational comments in every class and method — explain WHY, not just what. I need to understand the code for my interview.
3. Write clean OOP code: short focused classes (single responsibility), proper inheritance and interfaces where appropriate, avoid code duplication, use design patterns where they make sense (e.g. Strategy, Template Method). Each class should do one thing well.

The project is already set up with Spring Boot 3.4.2, Java 21, PostgreSQL, JPA, Lombok, and Commons CSV. Docker Compose is configured for the DB.

Please start by running /init to understand the project structure, then implement everything in this order:

1. Database schema (entities): User, Project, Ticket, Comment, AuditLog, Dependency, Attachment, CommentMention
2. Repositories (Spring Data JPA)
3. Services with full business logic
4. REST Controllers for all APIs:
   - Users CRUD
   - Projects CRUD + soft delete/restore
   - Tickets CRUD + soft delete/restore + CSV export/import
   - Comments + @mention parsing
   - Audit Log (read-only, auto-populated)
   - Ticket Dependencies
   - Attachments (file upload)
   - Mentions per user (paginated)
   - Workload API
   - Auto-Escalation scheduler (escalate priority when dueDate passed)
   - Auto-Assignment (assign to least-loaded DEVELOPER in project)
5. Global exception handling with proper HTTP status codes
6. Input validation on all request bodies
7. Integration tests

Use clean architecture: separate packages for entity, repository, service, controller, dto, exception.
Follow RESTful conventions as defined in the README.md file in this project.
Make sure the app compiles and all tests pass.

start with the entity classes
```

---

## User Management Prompt

```text
We are now implementing features one by one, strictly following the requirements document. We are currently at section 2.1 - User Management.

Here is what needs to be done for 2.1:

REPOSITORY (UserRepository):
- Add findByUsername(String username) → Optional<User>
- Add findByEmail(String email) → Optional<User>
- Add existsByUsername(String username) → boolean
- Add existsByEmail(String email) → boolean

SERVICE (UserService):
- createUser: validate unique username + email, hash password with BCrypt, save, return UserResponse
- getUserById: fetch by ID, throw ResourceNotFoundException if not found
- getAllUsers: return all users as List<UserResponse>
- updateUser: POST /users/update/:userId — update only fullName and role (partial update, null fields are ignored)
- deleteUser: delete by ID, throw ResourceNotFoundException if not found

CONTROLLER (UserController):
- GET /users → getAllUsers
- GET /users/:userId → getUserById
- POST /users → createUser
- POST /users/update/:userId → updateUser
- DELETE /users/:userId → deleteUser
- All endpoints return 200 OK

IMPORTANT RULES:
- Show me each file before writing it and wait for my approval
- Add clear comments explaining WHY, not just what
- Password must never appear in any response
- BCrypt dependency needs to be added to pom.xml
```

---

## Schema Synchronization Prompt

```text
The schema.sql is out of sync with the entities we updated.

Please fix schema.sql — add these missing columns:

1. users table: add `password VARCHAR(255) NOT NULL DEFAULT ''`
2. tickets table: add `is_overdue BOOLEAN NOT NULL DEFAULT FALSE` and `version BIGINT NOT NULL DEFAULT 0`
3. comments table: add `version BIGINT NOT NULL DEFAULT 0`

After fixing schema.sql, try to build the project:
./mvnw clean package -DskipTests

Show me the updated schema.sql before writing it.
```

---

## Security / JWT Debugging Prompt

```text
There is a bug in the security configuration.

POST /auth/login is returning 401 instead of working as a public endpoint.

Please check SecurityConfig — the permitAll() for /auth/login might not be working correctly.

Also verify that JwtAuthenticationFilter is not intercepting the /auth/login endpoint before the security rules apply.
```

---

## Postman Testing Prompt

```text
before we continue i want you to write me a list of tests that i do in the postman:
url + kind of http reqest + body + auto ? yes or no + acspected output
```

---

## Attachment Upload Bug Prompt

```text
The attachment upload endpoint returns 500 Internal Server Error.

PostgreSQL error:

ERROR: column "data" is of type bytea but expression is of type bigint

The problem is likely in the Attachment entity mapping.

Please inspect:
- Attachment entity
- AttachmentService.upload(...)
- schema.sql attachments table
- any DTO/request mapping related to attachments

The DB column "data" is bytea, so the entity field should probably be:

@Lob
private byte[] data;

Right now Hibernate is trying to insert a bigint into the bytea column.

Please fix the entity mapping and any related code so multipart file uploads work correctly.

Expected behavior:
- POST /tickets/{id}/attachments with multipart/form-data
- uploaded file content is stored correctly in PostgreSQL
- endpoint returns 200 OK

Do not change the API contract unless necessary.
```

---

## Attachment Management Audit Prompt

```text
Audit check + implement if needed: Section 3.3 (Attachment Management)

First, check the codebase and report ONE of:

✅ Fully implemented
⚠️ Partially implemented – list what's missing
❌ Not implemented

What to check:

Does an Attachment entity/table exist with fields for filename, content type, file data, size, and ticketId?
Is there a POST /tickets/{ticketId}/attachments endpoint accepting multipart file field?
Is there a GET /tickets/{ticketId}/attachments endpoint listing attachments for a ticket?
Is there a GET /tickets/{ticketId}/attachments/{attachmentId} endpoint for downloading a file?
Is there a DELETE /tickets/{ticketId}/attachments/{attachmentId} endpoint?
Are these validations enforced: max 10 MB, allowed types only (image/png, image/jpeg, application/pdf, text/plain)?
Is max file size configured in application.yaml?

Then act based on the result:

If ✅ → stop, do nothing.
If ⚠️ or ❌ → implement only what's missing, without changing existing code structure or patterns.
```