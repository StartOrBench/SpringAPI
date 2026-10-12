SELECT id, roster_id, player_id, def_id
FROM fantasy_rosters
WHERE roster_id IN (?, ?)
ORDER BY id
