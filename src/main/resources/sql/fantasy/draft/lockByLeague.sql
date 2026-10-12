-- Row lock serializes everything that changes a league's draft (order edits, start, picks).
SELECT draft_id, league_id, draft_type, status, rounds, scheduled_at, created_at, started_at, completed_at
FROM drafts
WHERE league_id = ?
FOR UPDATE
