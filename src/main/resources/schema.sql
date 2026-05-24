-- Drop old placeholder table from the starter template
DROP TABLE IF EXISTS task;

-- Users: people who own projects, get assigned tickets, and write comments
CREATE TABLE IF NOT EXISTS users (
    id        BIGSERIAL    PRIMARY KEY,
    username  VARCHAR(50)  NOT NULL UNIQUE,
    email     VARCHAR(100) NOT NULL UNIQUE,
    full_name VARCHAR(100) NOT NULL,
    role      VARCHAR(20)  NOT NULL
);

-- Projects: top-level containers grouping related tickets
CREATE TABLE IF NOT EXISTS projects (
    id          BIGSERIAL    PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    description TEXT,
    owner_id    BIGINT       NOT NULL REFERENCES users(id),
    deleted     BOOLEAN      NOT NULL DEFAULT FALSE
);

-- Tickets: the core work items tracked in the system
CREATE TABLE IF NOT EXISTS tickets (
    id          BIGSERIAL    PRIMARY KEY,
    title       VARCHAR(200) NOT NULL,
    description TEXT,
    status      VARCHAR(20)  NOT NULL DEFAULT 'TODO',
    priority    VARCHAR(20)  NOT NULL DEFAULT 'MEDIUM',
    type        VARCHAR(20)  NOT NULL,
    project_id  BIGINT       NOT NULL REFERENCES projects(id),
    assignee_id BIGINT       REFERENCES users(id),
    due_date    TIMESTAMP WITH TIME ZONE,
    is_overdue  BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted     BOOLEAN      NOT NULL DEFAULT FALSE,
    -- Used by JPA optimistic locking: incremented on every UPDATE
    version     BIGINT       NOT NULL DEFAULT 0,
    created_at  TIMESTAMP WITH TIME ZONE  NOT NULL DEFAULT NOW()
);

-- Comments: user-written notes on a ticket
CREATE TABLE IF NOT EXISTS comments (
    id         BIGSERIAL   PRIMARY KEY,
    ticket_id  BIGINT      NOT NULL REFERENCES tickets(id),
    author_id  BIGINT      NOT NULL REFERENCES users(id),
    content    TEXT        NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    version    BIGINT      NOT NULL DEFAULT 0
);

-- Comment mentions: one row per resolved @username in a comment
-- The unique constraint prevents duplicate rows if a name appears twice
CREATE TABLE IF NOT EXISTS comment_mentions (
    id                BIGSERIAL PRIMARY KEY,
    comment_id        BIGINT    NOT NULL REFERENCES comments(id),
    mentioned_user_id BIGINT    NOT NULL REFERENCES users(id),
    UNIQUE (comment_id, mentioned_user_id)
);

-- Audit logs: immutable append-only record of every state-changing action
-- performed_by is nullable because SYSTEM actor actions have no user
CREATE TABLE IF NOT EXISTS audit_logs (
    id           BIGSERIAL   PRIMARY KEY,
    action       VARCHAR(20) NOT NULL,
    entity_type  VARCHAR(50) NOT NULL,
    entity_id    BIGINT      NOT NULL,
    performed_by BIGINT      REFERENCES users(id),
    actor        VARCHAR(10) NOT NULL,
    timestamp    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

-- Dependencies: "blocked_ticket is blocked by blocker_ticket"
-- The unique constraint prevents adding the same blocker twice
CREATE TABLE IF NOT EXISTS dependencies (
    id                BIGSERIAL PRIMARY KEY,
    blocked_ticket_id BIGINT    NOT NULL REFERENCES tickets(id),
    blocker_ticket_id BIGINT    NOT NULL REFERENCES tickets(id),
    UNIQUE (blocked_ticket_id, blocker_ticket_id)
);

-- Attachments: binary files stored against tickets (bytea = PostgreSQL binary type)
CREATE TABLE IF NOT EXISTS attachments (
    id           BIGSERIAL    PRIMARY KEY,
    ticket_id    BIGINT       NOT NULL REFERENCES tickets(id),
    filename     VARCHAR(255) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    file_size    BIGINT       NOT NULL DEFAULT 0,
    data         BYTEA        NOT NULL,
    uploaded_at  TIMESTAMP WITH TIME ZONE  NOT NULL DEFAULT NOW()
);
