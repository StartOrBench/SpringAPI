SELECT d.def_id, d.team_abbr, t.full_name AS team_name
FROM nfl_defenses d
JOIN nfl_team_info t ON t.team_key = d.team_abbr
WHERE d.team_abbr = ?
