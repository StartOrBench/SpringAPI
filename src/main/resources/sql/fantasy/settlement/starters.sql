-- Every starter of every team in the league for the week, with the stats needed to score and to tell whether
-- those stats are final. Players: a row with fantasy_points is a final (nflverse) row; the live job never writes it.
-- team_final_loaded: some final player row exists for the starter's NFL team, so a starter with no row simply
-- did not play (0 points) rather than being waiting on the load.
SELECT w.team_id, w.player_id, w.def_id,
       COALESCE(p.position, 'DEF') AS position,
       EXISTS (SELECT 1 FROM nfl_scoreboard g
               WHERE g.season = w.season AND g.week = w.week
                 AND COALESCE(p.team_key, d.team_abbr) IN (g.home_team, g.away_team)) AS has_game,
       s.player_id IS NOT NULL AS has_player_row,
       s.fantasy_points IS NOT NULL AS player_final,
       s.fantasy_points_ppr AS fantasy_points_ppr,
       s.receptions AS receptions,
       COALESCE(s.fg_made_0_19, 0) + COALESCE(s.fg_made_20_29, 0) + COALESCE(s.fg_made_30_39, 0) AS fg_under_40,
       COALESCE(s.fg_made_40_49, 0) AS fg_40_49,
       COALESCE(s.fg_made_50_59, 0) + COALESCE(s.fg_made_60_, 0) AS fg_50_plus,
       COALESCE(s.fg_missed, 0) AS fg_missed,
       COALESCE(s.pat_made, 0) AS pat_made,
       ds.def_id IS NOT NULL AS has_def_row,
       ds.fantasy_points_ppr AS def_points,
       EXISTS (SELECT 1
               FROM nfl_player_weekly_stats f
               JOIN nfl_player_info fp ON fp.player_id = f.player_id
               WHERE f.season = w.season AND f.week = w.week AND f.fantasy_points IS NOT NULL
                 AND fp.team_key = COALESCE(p.team_key, d.team_abbr)) AS team_final_loaded
FROM fantasy_lineup_weekly w
JOIN fantasy_team_info t ON t.user_team_id = w.team_id
LEFT JOIN nfl_player_info p ON p.player_id = w.player_id
LEFT JOIN nfl_defenses d ON d.def_id = w.def_id
LEFT JOIN nfl_player_weekly_stats s ON s.player_id = w.player_id AND s.season = w.season AND s.week = w.week
LEFT JOIN nfl_defense_weekly_stats ds ON ds.def_id = w.def_id AND ds.season = w.season AND ds.week = w.week
WHERE t.league_id = ? AND w.season = ? AND w.week = ? AND w.is_starter
