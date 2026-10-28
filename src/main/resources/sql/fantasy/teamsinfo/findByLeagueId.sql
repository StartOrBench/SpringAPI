SELECT user_team_id, user_id, league_id, tot_points, wins, losses,
       team_name, owner_name
FROM fantasy_team_info
WHERE league_id = ?
ORDER BY wins DESC, losses ASC, tot_points DESC
