-- Maps ESPN's numeric player ids to ours. Only players in nfl_player_info can be rostered.
select l.espn_id as provider_id, l.player_id
from nfl_player_id_link l
         join nfl_player_info p on l.player_id = p.player_id
where l.espn_id in (:ids);
