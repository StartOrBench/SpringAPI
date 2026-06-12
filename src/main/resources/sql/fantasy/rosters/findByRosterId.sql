SELECT r.id, r.roster_id, r.player_id, r.def_id, r.is_starter,
       r.created_at, r.updated_at, d.team_abbr
FROM user_teams_rosters r
LEFT JOIN nfl_defenses d ON r.def_id = d.def_id
WHERE r.roster_id = ?
ORDER BY r.id
