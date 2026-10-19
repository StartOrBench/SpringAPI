INSERT INTO league_events (league_id, event_type, actor_user_id, subject_user_id, commissioner_only, payload)
VALUES (?, ?, ?, ?, ?, CAST(? AS jsonb))
