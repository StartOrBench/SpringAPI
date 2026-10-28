INSERT INTO fantasy_leagues
(commissioner_id, season, league_name, visibility, join_policy, roster_size, num_teams, league_rules, status)
VALUES
    (:commissionerId, :season, :leagueName, :visibility, :joinPolicy,
     :maxRosterSize, :numTeams, CAST(:rulesJson AS jsonb), 'PRE_DRAFT')
RETURNING league_id;
