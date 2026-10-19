INSERT INTO trade_requests (league_id, proposer_team_id, recipient_team_id, proposed_by, message)
VALUES (?, ?, ?, ?, ?)
RETURNING trade_id
