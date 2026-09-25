-- Update all current_week values

-- Daily roster update for fantasy_rosters. Each team's roster is replaced outright: a delete then a fresh
-- insert is the only way to drop players who were released, since they don't appear in the provider's data.
--
-- Run each league in one transaction so a failure can't leave a team with an empty roster.
-- Teams must already exist in fantasy_team_info; roster rows for unknown teams are skipped by the caller.

-- name: team_ids
-- Maps the provider's team ids to our roster_id (= fantasy_team_info.user_team_id) for one league.
select t.user_team_id, t.provider_team_id
from fantasy_team_info t
         join fantasy_leagues l on l.league_id = t.league_id
where l.provider = ? and l.external_id = ? and l.season = ?;

-- name: clear_roster
delete from fantasy_rosters where roster_id = ?;

-- name: insert_roster_player
-- Exactly one of player_id / def_id is set per row.
insert into fantasy_rosters (roster_id, player_id, def_id, is_starter) values (?, ?, ?, ?);
