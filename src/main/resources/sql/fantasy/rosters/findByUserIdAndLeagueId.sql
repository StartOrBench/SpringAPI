SELECT r.id, r.roster_id, r.player_id, r.def_id, r.is_starter,
       r.created_at, r.updated_at,
       COALESCE(p.full_name, d.team_abbr || ' Defense') AS player_name,
       COALESCE(p.position, 'DEF') AS position,
       COALESCE(d.team_abbr, p.team_key) AS team_abbr
FROM fantasy_team_info t
JOIN fantasy_rosters r ON r.roster_id = t.user_team_id
LEFT JOIN nfl_player_info p ON p.player_id = r.player_id
LEFT JOIN nfl_defenses d ON r.def_id = d.def_id
WHERE t.user_id = ?
  AND t.league_id = ?
ORDER BY r.is_starter DESC, position
