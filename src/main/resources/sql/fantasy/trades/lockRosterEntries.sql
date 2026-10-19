-- Locked in id order so two trades touching the same teams can't deadlock.
SELECT id, roster_id, player_id, def_id
FROM fantasy_rosters
WHERE roster_id IN (?, ?)
ORDER BY id
FOR UPDATE
