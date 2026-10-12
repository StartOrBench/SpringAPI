-- The most recent ACCEPTED trade, after this one, that moved any of this trade's players or defenses.
-- That trade has to be undone first.
SELECT later.trade_id
FROM trade_requests this_trade
JOIN trade_requests later ON later.league_id = this_trade.league_id
                         AND later.status = 'ACCEPTED'
                         AND later.trade_id <> this_trade.trade_id
                         AND later.responded_at > this_trade.responded_at
JOIN trade_items later_item ON later_item.trade_id = later.trade_id
JOIN trade_items this_item ON this_item.trade_id = this_trade.trade_id
                          AND ((later_item.player_id IS NOT NULL AND later_item.player_id = this_item.player_id)
                            OR (later_item.def_id IS NOT NULL AND later_item.def_id = this_item.def_id))
WHERE this_trade.trade_id = ?
ORDER BY later.responded_at DESC
LIMIT 1
