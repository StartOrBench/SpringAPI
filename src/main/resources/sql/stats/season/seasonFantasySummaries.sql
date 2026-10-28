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
),
defense_points AS (
    SELECT def_id, week, fantasy_points_ppr AS points
    FROM nfl_defense_weekly_stats
    WHERE season = (SELECT season FROM current_season)
)
-- The Players page's browse table: the same summary search returns, for every fantasy-position player with a
-- regular-season row this season, plus every defense. Exactly one of player_id / def_id is set.
SELECT
    p.player_id,
    NULL::uuid                AS def_id,
    ROUND(AVG(wp.points), 2)  AS avg_fantasy_points,
    ROUND(SUM(wp.points), 2)  AS total_fantasy_points,
    ps.proj_points            AS projected_fantasy_points,
    pw.points                 AS prev_week_fantasy_points
FROM nfl_player_info p
JOIN weekly_points wp ON wp.player_id = p.player_id
LEFT JOIN nfl_player_projected_stats ps
    ON p.player_id = ps.player_id
    AND ps.season = (SELECT season FROM current_season)
    AND ps.week   = (SELECT week FROM latest_projection)
LEFT JOIN weekly_points pw
    ON pw.player_id = p.player_id
    AND pw.week     = (SELECT week FROM prev_week)
WHERE p.position IN ('QB', 'RB', 'WR', 'TE', 'K')
GROUP BY p.player_id, ps.proj_points, pw.points
UNION ALL
SELECT
    NULL::uuid,
    d.def_id,
    ROUND(AVG(d.points), 2),
    ROUND(SUM(d.points), 2),
    NULL::numeric,
    MAX(d.points) FILTER (WHERE d.week = (SELECT week FROM prev_week))
FROM defense_points d
GROUP BY d.def_id
