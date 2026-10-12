INSERT INTO trade_items (trade_id, from_team_id, player_id, def_id)
VALUES (?, ?, CAST(? AS uuid), CAST(? AS uuid))
