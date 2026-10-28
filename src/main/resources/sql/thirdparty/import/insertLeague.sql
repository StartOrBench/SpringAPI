-- League import, step 1: seed the league the first time anyone imports it. League fields are locked once
-- created, except a league seeded before imports carried a slot layout (league_rules = {}) picks one up on re-import.
insert into fantasy_leagues (external_id, provider, commissioner_id, season, league_name, visibility,
                             join_policy, roster_size, num_teams, current_week, league_rules, draft_id)
values (:externalId, :provider, null, :season, :leagueName, :visibility,
        :joinPolicy, :rosterSize, :numTeams, :currentWeek, cast(:leagueRules as jsonb), :draftId)
on conflict (provider, external_id, season) do update
    set league_rules = excluded.league_rules
    where fantasy_leagues.league_rules = '{}'::jsonb
      and excluded.league_rules <> '{}'::jsonb;
