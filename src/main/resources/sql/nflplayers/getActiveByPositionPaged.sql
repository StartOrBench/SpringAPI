SELECT *
FROM nfl_player_info
WHERE active = true AND position = ?
LIMIT ? OFFSET ?
