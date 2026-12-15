CREATE TABLE contacts (
    owner_id TEXT NOT NULL REFERENCES account_users(id) ON DELETE CASCADE,
    contact_user_id TEXT NOT NULL REFERENCES account_users(id) ON DELETE CASCADE,
    created_at INTEGER NOT NULL,
    PRIMARY KEY (owner_id, contact_user_id),
    CHECK (owner_id <> contact_user_id)
);

CREATE TABLE direct_conversations (
    user_low_id TEXT NOT NULL REFERENCES account_users(id) ON DELETE CASCADE,
    user_high_id TEXT NOT NULL REFERENCES account_users(id) ON DELETE CASCADE,
    conversation_id TEXT NOT NULL UNIQUE REFERENCES conversations(id) ON DELETE CASCADE,
    created_at INTEGER NOT NULL,
    PRIMARY KEY (user_low_id, user_high_id),
    CHECK (user_low_id < user_high_id)
);
CREATE INDEX direct_conversations_by_high ON direct_conversations(user_high_id, conversation_id);
