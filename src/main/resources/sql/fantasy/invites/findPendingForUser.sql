SELECT i.invite_id, i.league_id, l.league_name, inviter.username AS invited_by_username, i.created_at
FROM league_invites i
JOIN fantasy_leagues l ON l.league_id = i.league_id
LEFT JOIN users inviter ON inviter.user_id = i.invited_by
WHERE i.invited_user = ?
  AND i.status = 'PENDING'
ORDER BY i.created_at DESC, i.invite_id
