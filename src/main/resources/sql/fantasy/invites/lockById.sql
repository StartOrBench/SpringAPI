-- FOR UPDATE OF i so only the invite row is locked, not the user row it joins to.
SELECT i.invite_id, i.league_id, i.invited_user, u.username AS invited_username,
       i.invited_by, i.status, i.created_at, i.responded_at
FROM league_invites i
JOIN users u ON u.user_id = i.invited_user
WHERE i.invite_id = ?
FOR UPDATE OF i
