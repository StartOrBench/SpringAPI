INSERT INTO fantasy_leagues
(external_id, provider, season, league_name, roster_size, num_teams, league_rules)
VALUES
    (:externalId, :provider, :season, :leagueName, :rosterSize, :numTeams, :leagueRules::jsonb);