-- Params: league, status (null = any, bound twice), limit, offset. Newest first.
SELECT tr.trade_id, tr.league_id, tr.proposer_team_id, pt.team_name AS proposer_team_name,
       tr.recipient_team_id, rt.team_name AS recipient_team_name,
       tr.status, tr.message, tr.created_at, tr.responded_at, tr.reversed_at
FROM trade_requests tr
JOIN fantasy_team_info pt ON pt.user_team_id = tr.proposer_team_id
JOIN fantasy_team_info rt ON rt.user_team_id = tr.recipient_team_id
WHERE tr.league_id = ?
  AND (CAST(? AS text) IS NULL OR tr.status = CAST(? AS text))
ORDER BY tr.created_at DESC, tr.trade_id
LIMIT ? OFFSET ?
