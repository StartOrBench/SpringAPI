-- Starters become exactly the entries in :ids, everyone else on the team goes to the bench. Only rows that
-- actually change are written.
UPDATE fantasy_rosters
SET is_starter = (id IN (:ids)),
    updated_at = now()
WHERE roster_id = :rosterId
  AND is_starter <> (id IN (:ids))
