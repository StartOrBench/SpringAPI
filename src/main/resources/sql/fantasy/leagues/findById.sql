SELECT
    league_id, external_id, provider, commissioner_id, season, league_name,
    visibility, join_policy, roster_size, num_teams, current_week,
    league_rules, draft_id, created_at, updated_at
FROM fantasy_leagues
WHERE league_id = ?
