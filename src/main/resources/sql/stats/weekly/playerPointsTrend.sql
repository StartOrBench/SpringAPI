-- Every regular-season week of one player's fantasy scoring, oldest week first.
--
-- Which season: the latest one in which the player has at least two scored weeks,
-- falling back to their latest season outright if none does. A trend needs two
-- points to exist, and a season that has only just kicked off has one week in the
-- table — so pinning this to MAX(season) would leave every player trendless until
-- around week 3. Each row carries its own `season` so the caller can label a
-- series that came from last season rather than this one.
WITH player_seasons AS (
    SELECT
        season,
        COUNT(*) FILTER (
            WHERE fantasy_points IS NOT NULL OR fantasy_points_ppr IS NOT NULL
        ) AS scored_weeks
    FROM nfl_player_weekly_stats
    WHERE player_id   = ?
      AND season_type = 'REG'
    GROUP BY season
),
target_season AS (
    SELECT season
    FROM player_seasons
    ORDER BY (scored_weeks >= 2) DESC, season DESC
    LIMIT 1
)
SELECT
    w.season,
    w.week,
    w.opponent_team,
    w.fantasy_points,
    w.fantasy_points_ppr
FROM nfl_player_weekly_stats w
WHERE w.player_id   = ?
  AND w.season      = (SELECT season FROM target_season)
  AND w.season_type = 'REG'
ORDER BY w.week
