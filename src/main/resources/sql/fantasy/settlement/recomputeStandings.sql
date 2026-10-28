-- Standings are rebuilt from every settled matchup of the league, never incremented, so running it twice
-- (or after a correction) gives the same numbers.
WITH sides AS (
    SELECT m.home AS team_id, m.home_points AS pf, m.away_points AS pa,
           (m.result = 'H')::int AS w, (m.result = 'A')::int AS l, (m.result = 'T')::int AS t
    FROM schedule_matchups m JOIN fantasy_league_schedule s ON s.schedule_id = m.schedule_id
    WHERE s.league_id = :leagueId AND m.settled_at IS NOT NULL AND m.home IS NOT NULL
    UNION ALL
    SELECT m.away, m.away_points, m.home_points,
           (m.result = 'A')::int, (m.result = 'H')::int, (m.result = 'T')::int
    FROM schedule_matchups m JOIN fantasy_league_schedule s ON s.schedule_id = m.schedule_id
    WHERE s.league_id = :leagueId AND m.settled_at IS NOT NULL AND m.away IS NOT NULL
), totals AS (
    SELECT team_id, sum(w) AS w, sum(l) AS l, sum(t) AS t, sum(pf) AS pf, sum(pa) AS pa
    FROM sides GROUP BY team_id
)
UPDATE fantasy_team_info f
SET wins = COALESCE(x.w, 0), losses = COALESCE(x.l, 0), ties = COALESCE(x.t, 0),
    tot_points = COALESCE(x.pf, 0), points_against = COALESCE(x.pa, 0), updated_at = now()
FROM fantasy_team_info f2
LEFT JOIN totals x ON x.team_id = f2.user_team_id
WHERE f.user_team_id = f2.user_team_id AND f.league_id = :leagueId
