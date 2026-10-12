-- Params: league, includeCommissionerOnly, limit, offset. Newest first.
SELECT event_id, league_id, event_type, actor_user_id, subject_user_id, payload, created_at
FROM league_events
WHERE league_id = ?
  AND (? OR NOT commissioner_only)
ORDER BY event_id DESC
LIMIT ? OFFSET ?
