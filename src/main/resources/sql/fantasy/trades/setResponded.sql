-- clock_timestamp(), not now(): now() is the transaction's start time, and "which accepted trade came later"
-- (findLaterTrade) must follow the order the rosters were actually changed, which the roster locks serialize.
UPDATE trade_requests SET status = ?, responded_at = clock_timestamp() WHERE trade_id = ?
