SELECT
    s.player_id,
    s.team,
    s.season,
    s.games,
    s.completions,
    s.attempts,
    s.passing_yards,
    s.passing_tds,
    s.interceptions,
    s.sacks,
    s.sack_yards,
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
FROM nfl_player_season_stats s
JOIN nfl_players p ON p.player_id = s.player_id
JOIN nfl_teams t   ON t.team_key  = p.team_key
WHERE t.team_id = ?
  AND s.season  = ?
ORDER BY s.fantasy_points DESC
