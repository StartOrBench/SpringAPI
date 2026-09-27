-- League import: a user links their provider account. Seeds the league (first time) or reuses it (already
-- seeded), then upserts every team's standings and replaces every team's roster.
--
-- Run each league, top to bottom, in one transaction:
--   insert_league -> league_id -> unlink_user -> per team: upsert_team -> clear_roster -> insert_roster_player

-- name: insert_league
-- League fields are locked once created: a league that's already seeded is left as is.
insert into fantasy_leagues (external_id, provider, commissioner_id, season, league_name, visibility,
                             join_policy, roster_size, num_teams, current_week, league_rules, draft_id)
values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
on conflict (external_id, provider, season) do nothing;

-- name: league_id
-- do nothing returns no row for a seeded league, so the id is always looked up.
select league_id from fantasy_leagues where provider = ? and external_id = ? and season = ?;

-- name: unlink_user
-- Clears the user's link in this league before re-linking, in case they now own a different team
-- (uq_user_league allows one team per user per league). upsert_team sets it again.
update fantasy_team_info set user_id = null where league_id = ? and user_id = ?;

-- name: upsert_team
-- user_id is the importing user for their own team and null for everyone else's; coalesce keeps
-- links made by leaguemates who imported earlier.
insert into fantasy_team_info (league_id, user_id, provider_team_id, tot_points, wins, losses, team_name, owner_name)
values (?, ?, ?, ?, ?, ?, ?, ?)
on conflict (league_id, provider_team_id) do update set
    user_id    = coalesce(excluded.user_id, fantasy_team_info.user_id),
    tot_points = excluded.tot_points,
    wins       = excluded.wins,
    losses     = excluded.losses,
    team_name  = excluded.team_name,
    owner_name = excluded.owner_name,
    updated_at = now()
returning user_team_id;

-- name: clear_roster
delete from fantasy_rosters where roster_id = ?;

-- name: insert_roster_player
-- Exactly one of player_id / def_id is set per row.
insert into fantasy_rosters (roster_id, player_id, def_id, is_starter) values (?, ?, ?, ?);
