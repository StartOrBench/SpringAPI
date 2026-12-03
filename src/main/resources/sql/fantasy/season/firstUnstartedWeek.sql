-- The first NFL week of the season in which no game has started yet (NULL if there is none). "Started" matches
-- the lineup/trade lock's definition (fantasy/lock/teamStates.sql): a non-'pre' state, or a kickoff already past —
-- a backfilled schedule's untouched 'pre' rows for a week whose real kickoff has already happened must still count.
SELECT min(s.week)
FROM nfl_scoreboard s
WHERE s.season = ?
  AND NOT EXISTS (SELECT 1
                  FROM nfl_scoreboard g
                  WHERE g.season = s.season AND g.week = s.week
                    AND (g.game_state <> 'pre' OR g.game_datetime <= now()))
