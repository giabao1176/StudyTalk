CREATE TABLE feed_posts (
    id TEXT PRIMARY KEY NOT NULL,
    author_id TEXT NOT NULL REFERENCES account_users(id),
    kind TEXT NOT NULL CHECK (kind IN ('QUESTION', 'AI_SHARE')),
    body TEXT NOT NULL,
    created_at TEXT NOT NULL
);
CREATE INDEX feed_posts_order ON feed_posts(created_at DESC, id DESC);
CREATE TABLE feed_replies (
    id TEXT PRIMARY KEY NOT NULL,
    post_id TEXT NOT NULL REFERENCES feed_posts(id) ON DELETE CASCADE,
    author_id TEXT NOT NULL REFERENCES account_users(id),
    body TEXT NOT NULL,
    created_at TEXT NOT NULL
);
CREATE INDEX feed_replies_by_post ON feed_replies(post_id, created_at, id);
