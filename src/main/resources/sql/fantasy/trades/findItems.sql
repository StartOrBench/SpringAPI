SELECT ti.trade_id, ti.from_team_id, ti.player_id, ti.def_id,
       COALESCE(p.full_name, dt.full_name || ' D/ST') AS name,
       COALESCE(p.position, 'DEF')                    AS position
FROM trade_items ti
LEFT JOIN nfl_player_info p ON p.player_id = ti.player_id
LEFT JOIN nfl_defenses d ON d.def_id = ti.def_id
LEFT JOIN nfl_team_info dt ON dt.team_key = d.team_abbr
WHERE ti.trade_id IN (:ids)
ORDER BY ti.trade_id, ti.item_id
