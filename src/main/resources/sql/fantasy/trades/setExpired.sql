-- clock_timestamp() like setResponded.sql; only a still-pending trade can expire.
UPDATE trade_requests SET status = 'EXPIRED', responded_at = clock_timestamp()
WHERE trade_id = ? AND status = 'PENDING'
