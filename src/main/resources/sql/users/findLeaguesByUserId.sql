SELECT l.league_id, l.external_id, l.provider, l.season, l.league_name,
       l.roster_size, l.num_teams, l.draft_id, l.league_rules,
       l.created_at, l.updated_at
FROM fantasy_leagues l
JOIN fantasy_team_info t ON t.league_id = l.league_id
WHERE t.user_id = ?
ORDER BY l.season DESC, l.league_name
