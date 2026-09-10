INSERT INTO users (google_subject, email, first_name, last_name, username)
VALUES (?, ?, ?, ?, ?)
ON CONFLICT (google_subject) DO NOTHING
