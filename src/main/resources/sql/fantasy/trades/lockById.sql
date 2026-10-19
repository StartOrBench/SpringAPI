-- FOR UPDATE OF tr so only the trade row is locked, not the teams it joins to.
SELECT tr.trade_id, tr.league_id, tr.proposer_team_id, pt.team_name AS proposer_team_name,
       tr.recipient_team_id, rt.team_name AS recipient_team_name,
       tr.status, tr.message, tr.created_at, tr.responded_at, tr.reversed_at
FROM trade_requests tr
JOIN fantasy_team_info pt ON pt.user_team_id = tr.proposer_team_id
JOIN fantasy_team_info rt ON rt.user_team_id = tr.recipient_team_id
WHERE tr.trade_id = ?
FOR UPDATE OF tr
