SELECT EXISTS (
    SELECT 1 FROM league_invites
    WHERE league_id = ? AND invited_user = ? AND status = 'PENDING'
)
