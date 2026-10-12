SELECT user_team_id
FROM fantasy_team_info
WHERE league_id = ?
ORDER BY created_at, user_team_id
