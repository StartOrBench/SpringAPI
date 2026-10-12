UPDATE league_invites
SET status = ?, responded_at = now()
WHERE invite_id = ?
