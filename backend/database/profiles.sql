CREATE TABLE profiles (
    user_id TEXT PRIMARY KEY NOT NULL REFERENCES account_users(id) ON DELETE CASCADE,
    username TEXT COLLATE NOCASE UNIQUE,
    bio TEXT, status_text TEXT, school TEXT, major TEXT, class_name TEXT, birth_date TEXT,
    show_bio INTEGER NOT NULL DEFAULT 1 CHECK(show_bio IN (0,1)),
    show_study INTEGER NOT NULL DEFAULT 0 CHECK(show_study IN (0,1)),
    show_birth INTEGER NOT NULL DEFAULT 0 CHECK(show_birth IN (0,1)),
    avatar TEXT, cover TEXT,
    updated_at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS feed_posts_by_author ON feed_posts(author_id, created_at DESC);
