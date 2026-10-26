select player_id, fantasy_points_ppr
from nfl_player_weekly_stats
where season      = ?
  and week        = ?
  and season_type = 'REG'
