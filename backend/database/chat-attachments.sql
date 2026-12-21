CREATE TABLE chat_attachment_content (
    attachment_id TEXT PRIMARY KEY NOT NULL REFERENCES attachments(id),
    filename TEXT NOT NULL,
    content BLOB NOT NULL
);
