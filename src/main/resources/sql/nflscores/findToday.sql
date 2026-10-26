-- Today's games, plus any still in progress regardless of date (keeps a late-finishing game visible across a
-- local midnight rollover). Ordered by kickoff, for the live ticker.
select gameid, season, week, game_datetime, game_state, game_status, period, gameclock, home_team, home_score,
       away_team, away_score
from nfl_scoreboard
where game_datetime::date = current_date
   or game_state = 'in'
order by game_datetime;
