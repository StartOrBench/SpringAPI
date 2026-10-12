SELECT o.slot, o.team_id, t.team_name, t.owner_name
FROM draft_order o
JOIN fantasy_team_info t ON t.user_team_id = o.team_id
WHERE o.draft_id = ?
ORDER BY o.slot
