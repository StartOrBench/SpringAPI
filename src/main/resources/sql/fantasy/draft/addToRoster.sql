-- Drafted players start on the bench; the owner sets a lineup afterwards.
INSERT INTO fantasy_rosters (roster_id, player_id, def_id, is_starter)
VALUES (:rosterId, CAST(:playerId AS uuid), CAST(:defId AS uuid), false)
