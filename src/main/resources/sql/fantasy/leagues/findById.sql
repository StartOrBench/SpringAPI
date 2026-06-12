SELECT
    league_id, season, league_name, roster_size, num_teams,
    league_rules, draft_id, created_at, updated_at
FROM leagues
WHERE league_id = ?
