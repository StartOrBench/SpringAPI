-- League import, step 2: do nothing returns no row for a seeded league, so the id is always looked up.
select league_id from fantasy_leagues where provider = :provider and external_id = :externalId and season = :season;
