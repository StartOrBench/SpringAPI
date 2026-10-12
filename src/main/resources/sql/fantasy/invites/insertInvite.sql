INSERT INTO league_invites (league_id, invited_by, invited_user)
VALUES (?, ?, ?)
RETURNING invite_id
