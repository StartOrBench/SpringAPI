-- The pick on the clock: the lowest-numbered pick that hasn't been made yet.
SELECT dp.pick_no, dp.round, dp.slot, dp.team_id, t.team_name,
       dp.player_id, dp.def_id,
       CAST(NULL AS text) AS name, CAST(NULL AS text) AS position,
       dp.picked_by, dp.picked_at
FROM draft_picks dp
JOIN fantasy_team_info t ON t.user_team_id = dp.team_id
WHERE dp.draft_id = ?
  AND dp.player_id IS NULL AND dp.def_id IS NULL
ORDER BY dp.pick_no
LIMIT 1
