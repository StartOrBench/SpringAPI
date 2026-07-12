SELECT
    league_id, external_id, provider, season, league_name, roster_size, num_teams,
    league_rules, draft_id, created_at, updated_at
FROM fantasy_leagues
WHERE league_id = ?
