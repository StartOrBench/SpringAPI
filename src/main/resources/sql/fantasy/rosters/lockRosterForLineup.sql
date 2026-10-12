-- Row-locks the team's roster entries so two lineup changes for one team run one at a time.
SELECT r.id, r.roster_id, r.player_id, r.def_id, r.is_starter,
       r.created_at, r.updated_at,
       COALESCE(p.full_name, d.team_abbr || ' Defense') AS player_name,
       COALESCE(p.position, 'DEF') AS position,
       COALESCE(d.team_abbr, p.team_key) AS team_abbr
FROM fantasy_rosters r
LEFT JOIN nfl_player_info p ON p.player_id = r.player_id
LEFT JOIN nfl_defenses d ON r.def_id = d.def_id
WHERE r.roster_id = ?
ORDER BY r.id
FOR UPDATE OF r
