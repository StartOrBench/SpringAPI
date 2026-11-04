-- name: upsert_nfl_player_id_link
-- Fills ids that are missing; never overwrites a stored one. Runs before nfl_player_info.sql.
insert into nfl_player_id_link (gsis_id, sleeper_id, espn_id, fantasy_data_id)
    values (:gsisId, :sleeperId, :espnId, :fantasyDataId)
    on conflict (gsis_id) where gsis_id is not null do update set
        sleeper_id      = coalesce(nfl_player_id_link.sleeper_id, excluded.sleeper_id),
        espn_id         = coalesce(nfl_player_id_link.espn_id, excluded.espn_id),
        fantasy_data_id = coalesce(nfl_player_id_link.fantasy_data_id, excluded.fantasy_data_id),
        updated_at      = now()
    where (nfl_player_id_link.sleeper_id is null and excluded.sleeper_id is not null)
       or (nfl_player_id_link.espn_id is null and excluded.espn_id is not null)
       or (nfl_player_id_link.fantasy_data_id is null and excluded.fantasy_data_id is not null);
