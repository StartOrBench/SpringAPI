SELECT *
FROM nfl_players
WHERE active = true AND position = ?
LIMIT ? OFFSET ?
