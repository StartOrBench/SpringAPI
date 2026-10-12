INSERT INTO drafts (league_id, draft_type, rounds, scheduled_at)
VALUES (?, ?, ?, ?)
RETURNING draft_id
