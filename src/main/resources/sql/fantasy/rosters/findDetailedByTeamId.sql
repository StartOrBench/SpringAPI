SELECT r.id, r.roster_id, r.player_id, r.def_id, r.is_starter,
       r.created_at, r.updated_at,
       COALESCE(p.full_name, d.team_abbr || ' Defense') AS player_name,
       COALESCE(p.position, 'DEF') AS position,
       COALESCE(d.team_abbr, p.team_key) AS team_abbr
FROM fantasy_rosters r
LEFT JOIN nfl_player_info p ON p.player_id = r.player_id
LEFT JOIN nfl_defenses d ON r.def_id = d.def_id
WHERE r.roster_id = ?
ORDER BY r.is_starter DESC, position, player_name, r.id
