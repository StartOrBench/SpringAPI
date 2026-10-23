update nfl_player_weekly_stats set team = 'LAR' where team = 'LA';
update nfl_player_weekly_stats set opponent_team = 'LAR' where opponent_team = 'LA';
update nfl_player_seasonal_stats set team = 'LAR' where team = 'LA';
update nfl_team_weekly_stats set opponent_team = 'LAR' where opponent_team = 'LA';

update nfl_scoreboard set home_team = 'WAS' where home_team = 'WSH';
update nfl_scoreboard set away_team = 'WAS' where away_team = 'WSH';
