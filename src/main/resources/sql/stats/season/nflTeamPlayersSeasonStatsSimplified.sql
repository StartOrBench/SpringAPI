SELECT
    s.player_id,
    s.team,
    s.season,
    s.games,
    s.completions,
    s.attempts,
    s.passing_yards,
    s.passing_tds,
    s.passing_interceptions,
    s.sacks_suffered,
    s.sack_yards_lost,
    s.sack_fumbles,
    s.passing_air_yards,
    s.passing_yards_after_catch,
    s.passing_epa,
    s.pacr,
    s.dakota,
    s.carries,
    s.rushing_yards,
    s.rushing_tds,
    s.rushing_fumbles,
    s.receptions,
    s.receiving_yards,
    s.receiving_tds,
    s.receiving_air_yards,
    s.receiving_yards_after_catch,
    s.special_teams_tds,
    s.fantasy_points,
    s.fantasy_points_ppr
FROM nfl_player_seasonal_stats s
JOIN nfl_player_info p ON p.player_id = s.player_id
JOIN nfl_team_info t   ON t.team_key  = p.team_key
WHERE t.team_id = ?
  AND s.season  = ?
ORDER BY s.fantasy_points DESC
