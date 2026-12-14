CREATE TABLE ai_history (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id TEXT NOT NULL REFERENCES account_users(id) ON DELETE CASCADE,
    request_id TEXT NOT NULL,
    mode TEXT NOT NULL CHECK (mode IN ('explain','summarize','quiz')),
    question TEXT NOT NULL CHECK (length(question) BETWEEN 1 AND 4000),
    answer TEXT NOT NULL CHECK (length(answer) BETWEEN 1 AND 8000),
    source TEXT NOT NULL CHECK (source IN ('mock','openai')),
    created_at INTEGER NOT NULL,
    UNIQUE(user_id, request_id)
);
CREATE INDEX ai_history_by_owner ON ai_history(user_id, id DESC);
