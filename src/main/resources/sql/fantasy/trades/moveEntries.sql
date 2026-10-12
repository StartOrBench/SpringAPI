-- Moved players always arrive on the bench; the new owner sets them in a lineup.
UPDATE fantasy_rosters
SET roster_id = :toTeam, is_starter = false, updated_at = now()
WHERE id IN (:ids)
