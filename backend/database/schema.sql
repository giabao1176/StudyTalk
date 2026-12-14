-- Account owns account_users and account_sessions. Only install these tables once.
CREATE TABLE conversations (
    id TEXT PRIMARY KEY NOT NULL,
    type TEXT NOT NULL CHECK (type IN ('DIRECT', 'GROUP')),
    name TEXT,
    CHECK (type <> 'GROUP' OR (typeof(name) = 'text' AND length(trim(name,
        char(9,10,11,12,13,32,133,160,5760,8192,8193,8194,8195,8196,8197,
             8198,8199,8200,8201,8202,8232,8233,8239,8287,12288,65279))) > 0))
);

CREATE TABLE memberships (
    conversation_id TEXT NOT NULL REFERENCES conversations(id),
    user_id TEXT NOT NULL REFERENCES account_users(id),
    role TEXT NOT NULL CHECK (role IN ('ADMIN', 'MEMBER')),
    PRIMARY KEY (conversation_id, user_id)
);
CREATE INDEX memberships_by_user ON memberships(user_id, conversation_id);

CREATE TABLE group_creations (
    creator_id TEXT NOT NULL REFERENCES account_users(id),
    request_id TEXT NOT NULL,
    payload_hash TEXT NOT NULL,
    conversation_id TEXT NOT NULL UNIQUE REFERENCES conversations(id),
    PRIMARY KEY (creator_id, request_id)
);

CREATE TABLE messages (
    id TEXT PRIMARY KEY NOT NULL,
    conversation_id TEXT NOT NULL REFERENCES conversations(id),
    sender_id TEXT NOT NULL REFERENCES account_users(id),
    client_message_id TEXT NOT NULL,
    type TEXT NOT NULL CHECK (type IN ('TEXT', 'IMAGE', 'AUDIO', 'FILE')),
    body TEXT,
    created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    UNIQUE (conversation_id, sender_id, client_message_id)
);
CREATE INDEX messages_by_conversation ON messages(conversation_id, created_at, id);

CREATE TABLE attachments (
    id TEXT PRIMARY KEY NOT NULL,
    message_id TEXT NOT NULL REFERENCES messages(id),
    storage_key TEXT NOT NULL UNIQUE,
    mime_type TEXT NOT NULL,
    size_bytes INTEGER NOT NULL CHECK (typeof(size_bytes) = 'integer' AND size_bytes >= 0)
);
CREATE INDEX attachments_by_message ON attachments(message_id);
