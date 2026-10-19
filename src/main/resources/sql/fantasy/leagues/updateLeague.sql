-- Null parameter = leave the column as is. Explicit casts so Postgres can type a null bind.
UPDATE fantasy_leagues
SET league_name = COALESCE(CAST(:leagueName AS varchar), league_name),
    visibility  = COALESCE(CAST(:visibility AS varchar), visibility),
    join_policy = COALESCE(CAST(:joinPolicy AS varchar), join_policy),
    num_teams   = COALESCE(CAST(:numTeams AS int), num_teams),
    roster_size = COALESCE(CAST(:rosterSize AS int), roster_size),
    league_rules = COALESCE(CAST(:rulesJson AS jsonb), league_rules),
    updated_at  = now()
WHERE league_id = :leagueId
RETURNING league_id;
