SELECT r.player_id, r.def_id, r.roster_id
FROM fantasy_rosters r
JOIN fantasy_team_info t ON t.user_team_id = r.roster_id
WHERE t.league_id = ?
