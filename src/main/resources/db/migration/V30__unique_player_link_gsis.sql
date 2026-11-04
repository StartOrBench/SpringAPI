-- One link row per gsis_id, so the player job can upsert on it. Duplicates with no nfl_player_info row lose their
-- gsis_id (the row and its other ids stay); two duplicates that both have info rows fail the index on purpose.
update nfl_player_id_link
set gsis_id = null, updated_at = now()
where player_id in (
    select player_id from (
        select l.player_id,
               i.player_id is not null as has_info,
               row_number() over (partition by l.gsis_id
                                  order by (i.player_id is not null) desc,
                                           (l.sleeper_id is not null) desc,
                                           (l.fantasy_data_id is not null) desc,
                                           l.player_id) as rn
        from nfl_player_id_link l
                 left join nfl_player_info i using (player_id)
        where l.gsis_id is not null
    ) ranked
    where rn > 1 and not has_info
);

create unique index uq_player_link_gsis on nfl_player_id_link (gsis_id) where gsis_id is not null;

drop index if exists ix_player_link_gsis;
