-- Deleting a league removes only the rows scoped to it (teams, rosters, schedule, matchups).
-- Player / defense references run outward from fantasy_rosters, so nfl_* tables are never touched.

alter table fantasy_team_info
    drop constraint if exists fk_leagueid,
    add constraint fk_leagueid
        foreign key (league_id) references fantasy_leagues(league_id) on delete cascade;

alter table fantasy_rosters
    drop constraint if exists fk_rosterid,
    add constraint fk_rosterid
        foreign key (roster_id) references fantasy_team_info(user_team_id) on delete cascade;

-- league_id was int while fantasy_leagues.league_id is bigint
alter table fantasy_league_schedule
    drop constraint if exists fantasy_league_schedule_league_id_fkey;
alter table fantasy_league_schedule
    alter column league_id type bigint;
alter table fantasy_league_schedule
    add constraint fantasy_league_schedule_league_id_fkey
        foreign key (league_id) references fantasy_leagues(league_id) on delete cascade;

alter table schedule_matchups
    drop constraint if exists schedule_matchups_schedule_id_fkey,
    drop constraint if exists schedule_matchups_home_fkey,
    drop constraint if exists schedule_matchups_away_fkey,
    add constraint schedule_matchups_schedule_id_fkey
        foreign key (schedule_id) references fantasy_league_schedule(schedule_id) on delete cascade,
    add constraint schedule_matchups_home_fkey
        foreign key (home) references fantasy_team_info(user_team_id) on delete cascade,
    add constraint schedule_matchups_away_fkey
        foreign key (away) references fantasy_team_info(user_team_id) on delete cascade;
