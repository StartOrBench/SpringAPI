WITH season_stats AS (
    SELECT
        player_id,
        ROUND(AVG(fantasy_points), 2) AS avg_fantasy_points,
        ROUND(SUM(fantasy_points), 2) AS total_fantasy_points
    FROM nfl_player_weekly_stats
    WHERE season      = 2024
      AND season_type = 'REG'
    GROUP BY player_id
)
SELECT
    p.player_id,
    p.full_name,
    p.position,
    t.full_name                       AS team,
    w.fantasy_points,
    ss.avg_fantasy_points,
    ss.total_fantasy_points,
    pw.fantasy_points                 AS prev_week_fantasy_points
FROM nfl_player_weekly_stats w
JOIN nfl_players p              ON p.player_id    = w.player_id
JOIN nfl_player_id_link idl     ON idl.player_id  = p.player_id
JOIN nfl_teams t                ON t.team_key     = p.team_key
LEFT JOIN season_stats ss       ON ss.player_id   = w.player_id
LEFT JOIN nfl_player_weekly_stats pw
    ON pw.player_id   = w.player_id
   AND pw.season      = 2024
   AND pw.week        = w.week - 1
   AND pw.season_type = 'REG'
WHERE w.season      = 2024
  AND w.week        = ?
  AND w.season_type = 'REG'
  AND idl.sleeper_id = ?
