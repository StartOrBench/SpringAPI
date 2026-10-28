-- The first NFL week of the season in which no game has started yet (NULL if there is none).
SELECT min(s.week)
FROM nfl_scoreboard s
WHERE s.season = ?
  AND NOT EXISTS (SELECT 1
                  FROM nfl_scoreboard g
                  WHERE g.season = s.season AND g.week = s.week AND g.game_state <> 'pre')
