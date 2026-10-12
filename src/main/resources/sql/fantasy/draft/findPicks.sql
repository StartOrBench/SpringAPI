-- Made picks only, pick_no > ?, in draft order. Names come from the player or the defense's team.
SELECT dp.pick_no, dp.round, dp.slot, dp.team_id, t.team_name,
       dp.player_id, dp.def_id,
       COALESCE(p.full_name, dt.full_name || ' D/ST') AS name,
       COALESCE(p.position, 'DEF')                    AS position,
       dp.picked_by, dp.picked_at
FROM draft_picks dp
JOIN fantasy_team_info t ON t.user_team_id = dp.team_id
LEFT JOIN nfl_player_info p ON p.player_id = dp.player_id
LEFT JOIN nfl_defenses d ON d.def_id = dp.def_id
LEFT JOIN nfl_team_info dt ON dt.team_key = d.team_abbr
WHERE dp.draft_id = ?
  AND dp.pick_no > ?
  AND (dp.player_id IS NOT NULL OR dp.def_id IS NOT NULL)
ORDER BY dp.pick_no
