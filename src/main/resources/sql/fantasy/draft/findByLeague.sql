SELECT draft_id, league_id, draft_type, status, rounds, scheduled_at, created_at, started_at, completed_at
FROM drafts
WHERE league_id = ?
