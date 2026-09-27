-- Daily roster update, step 1 of 2: clear each roster in the batch. Run once per distinct roster_id, before
-- the inserts. A delete then a fresh insert is the simplest way to drop released players, since they don't
-- appear in the provider's data. Runs in the same transaction as fantasy_rosters_insert.sql.
delete from fantasy_rosters where roster_id = :rosterId;
