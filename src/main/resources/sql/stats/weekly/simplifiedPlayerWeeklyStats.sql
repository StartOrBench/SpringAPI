WITH current_season AS (
    SELECT max(season) AS season FROM nfl_player_weekly_stats WHERE season_type = 'REG'
),
season_stats AS (
    SELECT
        player_id,
        ROUND(AVG(fantasy_points_ppr), 2) AS avg_fantasy_points,
        ROUND(SUM(fantasy_points_ppr), 2) AS total_fantasy_points
    FROM nfl_player_weekly_stats
    WHERE season      = (SELECT season FROM current_season)
      AND season_type = 'REG'
    GROUP BY player_id
)
SELECT
    p.player_id,
    p.full_name,
    p.position,
    t.full_name                       AS team,
    w.fantasy_points_ppr              AS fantasy_points,
    ss.avg_fantasy_points,
    ss.total_fantasy_points,
    pw.fantasy_points_ppr                 AS prev_week_fantasy_points,
    p.headshot_url
FROM nfl_player_weekly_stats w
JOIN nfl_player_info p          ON p.player_id    = w.player_id
JOIN nfl_team_info t            ON t.team_key     = p.team_key
LEFT JOIN season_stats ss       ON ss.player_id   = w.player_id
LEFT JOIN nfl_player_weekly_stats pw
    ON pw.player_id   = w.player_id
   AND pw.season      = (SELECT season FROM current_season)
   AND pw.week        = w.week - 1
   AND pw.season_type = 'REG'
WHERE w.season      = (SELECT season FROM current_season)
  AND w.week        = ?
  AND w.season_type = 'REG'
  AND w.player_id   = ?
