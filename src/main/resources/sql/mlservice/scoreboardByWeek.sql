-- ML service: every stored game of one season/week, ordered by kickoff.
select gameid, season, week, game_datetime, game_state, game_status, period, gameclock, home_team, home_score,
       away_team, away_score
from nfl_scoreboard
where season = :season
  and week = :week
order by game_datetime, gameid;
