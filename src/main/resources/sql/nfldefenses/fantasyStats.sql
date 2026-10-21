SELECT
    d.team_abbr,
    f.def_id,
    f.season,
    f.week,
    f.opponent_team,
    f.points_allowed,
    f.yards_allowed,
    f.sacks,
    f.sack_yards,
    f.qb_hits,
    f.interceptions,
    f.fumbles_forced,
    f.fumble_recoveries,
    f.def_tds,
    f.special_teams_tds,
    f.safeties,
    f.blocked_kicks,
    f.fantasy_points_ppr
FROM nfl_defense_weekly_stats f
JOIN nfl_defenses d ON d.def_id = f.def_id
WHERE d.team_abbr = ?
  AND f.season    = ?
  AND f.week      = ?
