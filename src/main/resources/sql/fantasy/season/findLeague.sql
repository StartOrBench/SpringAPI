SELECT league_id, provider, status, season, num_teams, num_weeks, start_week, current_week, league_rules
FROM fantasy_leagues
WHERE league_id = ?
