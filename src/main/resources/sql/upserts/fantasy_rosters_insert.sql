-- Daily roster update, step 2 of 2: one row per player. The pipeline sends rows already keyed by roster_id
-- (= fantasy_team_info.user_team_id). Exactly one of player_id / def_id is set per row.
insert into fantasy_rosters (roster_id, player_id, def_id, is_starter)
    values (:rosterId, :playerId, :defId, :isStarter);
