-- Weekly standings update, step 2: once per league in the batch, set the week to what the provider reports
-- (Sleeper settings.leg, ESPN currentMatchupPeriod). Setting rather than incrementing keeps a re-sent batch
-- harmless and corrects a league that was seeded with the wrong week.
update fantasy_leagues
set current_week = :currentWeek,
    updated_at   = now()
where league_id = :leagueId;
