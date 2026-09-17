INSERT INTO fantasy_team_info
    (league_id, user_id, tot_points, wins, losses, team_name, owner_name)
SELECT ?, u.user_id, 0, 0, 0, ?, u.username
FROM users u
WHERE u.user_id = ?
RETURNING user_team_id, user_id, league_id, tot_points, wins, losses,
          team_name, owner_name;
