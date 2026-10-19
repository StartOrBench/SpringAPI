-- Identity only (no password hash / provider credentials); matches the lower(email) unique index.
SELECT user_id, username FROM users WHERE lower(email) = lower(?)
