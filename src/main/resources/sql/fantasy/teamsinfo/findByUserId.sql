SELECT user_team_id, user_id, league_id, tot_points, wins, losses,
       team_name, owner_name
FROM fantasy_team_info t
JOIN fantasy_rosters r ON r.roster_id = t.user_team_id
JOIN nfl_player_info p ON p.player_id = r.player_id
WHERE t.user_id = ?
ORDER BY r.is_starter DESC, p.position
