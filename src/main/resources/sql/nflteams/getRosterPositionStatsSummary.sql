WITH current_season AS (
    SELECT MAX(season) AS season FROM nfl_player_weekly_stats
),
prev_week AS (
    SELECT MAX(week) AS week FROM nfl_player_weekly_stats
    WHERE season = (SELECT season FROM current_season)
),
latest_projection AS (
    SELECT MAX(week) AS week FROM nfl_player_projected_stats
    WHERE season = (SELECT season FROM current_season)
),
-- A player can have more than one historical row (one per ESPN injury_id); only the most
-- recently updated one reflects their current status.
latest_injury AS (
    SELECT DISTINCT ON (player_id) player_id, status AS injury_status
    FROM nfl_player_injuries
    ORDER BY player_id, updated_at DESC
)
SELECT
    p.player_id,
    p.full_name,
    p.position,
    ROUND(AVG(w.fantasy_points), 2)  AS avg_fantasy_points,
    ROUND(SUM(w.fantasy_points), 2)  AS total_fantasy_points,
    ps.proj_points                   AS projected_fantasy_points,
    pw.fantasy_points                AS prev_week_fantasy_points,
    li.injury_status                 AS injury_status
FROM nfl_player_info p
JOIN nfl_player_weekly_stats w
    ON p.player_id = w.player_id
    AND w.season = (SELECT season FROM current_season)
LEFT JOIN nfl_player_projected_stats ps
    ON p.player_id = ps.player_id
    AND ps.season = (SELECT season FROM current_season)
    AND ps.week   = (SELECT week FROM latest_projection)
LEFT JOIN nfl_player_weekly_stats pw
    ON p.player_id = pw.player_id
    AND pw.season = (SELECT season FROM current_season)
    AND pw.week   = (SELECT week FROM prev_week)
LEFT JOIN latest_injury li ON li.player_id = p.player_id
WHERE p.team_key = ?
  AND p.position = ?
GROUP BY p.player_id, p.full_name, p.position, ps.proj_points, pw.fantasy_points, li.injury_status
ORDER BY p.full_name
