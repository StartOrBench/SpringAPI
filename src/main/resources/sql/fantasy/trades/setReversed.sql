UPDATE trade_requests SET status = 'REVERSED', reversed_at = now(), reversed_by = ? WHERE trade_id = ?
