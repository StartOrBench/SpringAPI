SELECT trade_id FROM trade_requests WHERE league_id = ? AND status = 'PENDING' ORDER BY created_at
