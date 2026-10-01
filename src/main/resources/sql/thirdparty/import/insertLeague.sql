-- League import, step 1: seed the league the first time anyone imports it. League fields are locked once
-- created: a league that's already seeded is left as is.
insert into fantasy_leagues (external_id, provider, commissioner_id, season, league_name, visibility,
                             join_policy, roster_size, num_teams, current_week, league_rules, draft_id)
values (:externalId, :provider, null, :season, :leagueName, :visibility,
        :joinPolicy, :rosterSize, :numTeams, :currentWeek, cast(:leagueRules as jsonb), :draftId)
on conflict (provider, external_id, season) do nothing;
