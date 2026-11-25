WITH current_season AS (
    SELECT max(season) AS season FROM nfl_player_weekly_stats WHERE season_type = 'REG'
),
prev_week AS (
    SELECT max(week) AS week FROM nfl_player_weekly_stats
    WHERE season = (SELECT season FROM current_season) AND season_type = 'REG'
),
latest_projection AS (
    SELECT max(week) AS week FROM nfl_player_projected_stats
    WHERE season = (SELECT season FROM current_season)
),
-- A player can have more than one historical row (one per ESPN injury_id); only the most
-- recently updated one reflects their current status.
latest_injury AS (
    SELECT DISTINCT ON (player_id) player_id, status AS injury_status
    FROM nfl_player_injuries
    ORDER BY player_id, updated_at DESC
),
-- Callers can pin the projection to a specific week (e.g. a league's current_week, so this
-- lines up with the matchup totals computed from that same week in findMatchups.sql); falls
-- back to the latest week with projections loaded when no week is given.
requested_week AS (
    SELECT COALESCE(CAST(? AS integer), (SELECT week FROM latest_projection)) AS week
),
-- Regular-season PPR points per player-week. nflverse stores 0 for kickers, so they're scored here
-- with ScoringEngine's rules: FG under 40 = 3, 40-49 = 4, 50+ = 5, PAT = 1, missed FG = -1.
weekly_points AS (
    SELECT w.player_id,
           w.week,
           CASE WHEN p.position = 'K'
                THEN 3 * (coalesce(w.fg_made_0_19, 0) + coalesce(w.fg_made_20_29, 0) + coalesce(w.fg_made_30_39, 0))
                   + 4 * coalesce(w.fg_made_40_49, 0)
                   + 5 * (coalesce(w.fg_made_50_59, 0) + coalesce(w.fg_made_60_, 0))
                   + coalesce(w.pat_made, 0) - coalesce(w.fg_missed, 0)
                ELSE w.fantasy_points_ppr
           END AS points
    FROM nfl_player_weekly_stats w
    JOIN nfl_player_info p ON p.player_id = w.player_id
    WHERE w.season = (SELECT season FROM current_season)
      AND w.season_type = 'REG'
)
SELECT
    p.player_id,
    p.full_name,
    p.position,
    ROUND(AVG(wp.points), 2)  AS avg_fantasy_points,
    ROUND(SUM(wp.points), 2)  AS total_fantasy_points,
    ps.proj_points            AS projected_fantasy_points,
    pw.points                 AS prev_week_fantasy_points,
    li.injury_status          AS injury_status
FROM nfl_player_info p
LEFT JOIN weekly_points wp ON wp.player_id = p.player_id
LEFT JOIN nfl_player_projected_stats ps
    ON p.player_id = ps.player_id
    AND ps.season = (SELECT season FROM current_season)
    AND ps.week   = (SELECT week FROM requested_week)
LEFT JOIN weekly_points pw
    ON pw.player_id = p.player_id
    AND pw.week     = (SELECT week FROM prev_week)
LEFT JOIN latest_injury li ON li.player_id = p.player_id
WHERE p.player_id = ?
GROUP BY p.player_id, p.full_name, p.position, ps.proj_points, pw.points, li.injury_status
