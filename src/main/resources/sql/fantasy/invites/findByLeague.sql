SELECT i.invite_id, i.league_id, i.invited_user, u.username AS invited_username,
       i.invited_by, i.status, i.created_at, i.responded_at
FROM league_invites i
JOIN users u ON u.user_id = i.invited_user
WHERE i.league_id = ?
ORDER BY i.created_at DESC, i.invite_id
