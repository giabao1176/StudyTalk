-- A receipt belongs to the current membership and disappears when it is removed.
CREATE TABLE chat_read_receipts (
    conversation_id TEXT NOT NULL,
    user_id TEXT NOT NULL,
    message_id TEXT NOT NULL REFERENCES messages(id),
    PRIMARY KEY (conversation_id, user_id),
    FOREIGN KEY (conversation_id, user_id)
        REFERENCES memberships(conversation_id, user_id) ON DELETE CASCADE
);
