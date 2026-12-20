CREATE TABLE feed_attachments (
    post_id TEXT PRIMARY KEY NOT NULL REFERENCES feed_posts(id) ON DELETE CASCADE,
    filename TEXT NOT NULL,
    mime_type TEXT NOT NULL,
    content BLOB NOT NULL,
    size_bytes INTEGER NOT NULL CHECK (size_bytes > 0 AND size_bytes <= 4194304 AND length(content) = size_bytes)
);
