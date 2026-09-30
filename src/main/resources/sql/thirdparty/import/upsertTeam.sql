-- League import, step 4, once per team: userId is the importing user for their own team and null for
-- everyone else's; coalesce keeps links made by leaguemates who imported earlier. Returns the roster_id.
insert into fantasy_team_info (league_id, user_id, provider_team_id, tot_points, wins, losses, team_name, owner_name)
values (:leagueId, :userId, :providerTeamId, :totPoints, :wins, :losses, :teamName, :ownerName)
on conflict (league_id, provider_team_id) do update set
    user_id    = coalesce(excluded.user_id, fantasy_team_info.user_id),
    tot_points = excluded.tot_points,
    wins       = excluded.wins,
    losses     = excluded.losses,
    team_name  = excluded.team_name,
    owner_name = excluded.owner_name,
    updated_at = now()
returning user_team_id;
