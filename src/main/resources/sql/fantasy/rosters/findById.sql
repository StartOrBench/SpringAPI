SELECT r.id, r.roster_id, r.player_id, r.def_id, r.is_starter,
       r.created_at, r.updated_at, d.team_abbr, ti.logo_url
FROM fantasy_rosters r
LEFT JOIN nfl_defenses d ON r.def_id = d.def_id
LEFT JOIN nfl_team_info ti ON d.team_abbr = ti.team_key
WHERE r.id = ?
