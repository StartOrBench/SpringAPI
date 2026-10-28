-- Per NFL team, for one scoreboard week and the instant :at:
--   has_game     - the scoreboard has a game for the team that week
--   started      - one of the team's games has begun (state past 'pre', or kickoff at or before :at)
--   week_started - any game that week has begun (used to fail closed on a team whose game row is missing)
--   bye_week     - the team's bye (nfl_team_info)
SELECT t.team_key,
       EXISTS (SELECT 1 FROM nfl_scoreboard g
               WHERE g.season = :season AND g.week = :week
                 AND t.team_key IN (g.home_team, g.away_team)) AS has_game,
       EXISTS (SELECT 1 FROM nfl_scoreboard g
               WHERE g.season = :season AND g.week = :week
                 AND t.team_key IN (g.home_team, g.away_team)
                 AND (g.game_state <> 'pre' OR g.game_datetime <= :at)) AS started,
       EXISTS (SELECT 1 FROM nfl_scoreboard g
               WHERE g.season = :season AND g.week = :week
                 AND (g.game_state <> 'pre' OR g.game_datetime <= :at)) AS week_started,
       t.bye_week
FROM nfl_team_info t
WHERE t.team_key IN (:teams)
