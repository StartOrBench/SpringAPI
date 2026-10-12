-- A defense's raw defensive stats for one regular-season week. Points/yards allowed aren't stored here.
SELECT d.def_id, d.team_abbr, t.full_name AS team_name,
       w.season, w.week, w.opponent_team,
       w.def_sacks, w.def_sack_yards, w.def_qb_hits,
       w.def_interceptions, w.def_interception_yards, w.def_pass_defended,
       w.def_tackles_for_loss, w.def_fumbles_forced, w.fumble_recovery_opp,
       w.def_tds, w.fumble_recovery_tds, w.special_teams_tds,
       w.def_safeties, w.def_punt_blocks, w.def_pat_blocks, w.def_fg_blocks
FROM nfl_team_weekly_stats w
JOIN nfl_team_info t ON t.team_id = w.team_id
JOIN nfl_defenses d ON d.team_abbr = t.team_key
WHERE d.team_abbr = ?
  AND w.season = ?
  AND w.week = ?
  AND w.season_type = 'REG'
