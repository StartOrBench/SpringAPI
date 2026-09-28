SELECT user_team_id, user_id, league_id, tot_points, wins, losses,
       team_name, owner_name
FROM fantasy_team_info
WHERE user_id = ?
ORDER BY league_id, user_team_id
