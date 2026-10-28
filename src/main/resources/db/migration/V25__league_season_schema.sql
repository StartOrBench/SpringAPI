-- Native-league season engine, part 1 (change 0c4j5): league status and season length, ties / points against,
-- per-matchup points, and the per-week lineup table that weekly settlement reads.
-- Every new column has a default or is nullable so existing rows, imported leagues and the database_local
-- seeding scripts keep working.

-- League phase. NULL for imported (non-SOB) leagues, whose phase belongs to the provider.
alter table fantasy_leagues
    add column if not exists status varchar(30),
    add column if not exists num_weeks int,
    add column if not exists start_week int;

alter table fantasy_leagues
    drop constraint if exists chk_league_status,
    add constraint chk_league_status
        check (status is null or status in
               ('PRE_DRAFT', 'DRAFTING', 'DRAFT_COMPLETE', 'IN_SEASON', 'REGULAR_SEASON_COMPLETE')),
    drop constraint if exists chk_league_weeks,
    add constraint chk_league_weeks
        check ((num_weeks is null or num_weeks between 1 and 18) and (start_week is null or start_week between 1 and 18));

-- Backfill native leagues from the state of their draft.
update fantasy_leagues l
set status = case coalesce((select d.status from drafts d where d.league_id = l.league_id), 'NOT_STARTED')
                 when 'IN_PROGRESS' then 'DRAFTING'
                 when 'COMPLETED' then 'DRAFT_COMPLETE'
                 else 'PRE_DRAFT'
    end
where l.provider = 'SOB'
  and l.status is null;

-- Standings: a tie has somewhere to live, and points against.
alter table fantasy_team_info
    add column if not exists ties int not null default 0,
    add column if not exists points_against numeric not null default 0;

-- Matchups carry each side's points once settled.
alter table schedule_matchups
    add column if not exists home_points numeric,
    add column if not exists away_points numeric,
    add column if not exists settled_at timestamptz;

-- A team plays at most once per schedule week, on either side: makes schedule generation safe to re-run.
-- The two indexes stop a team being home twice or away twice; the trigger closes the home-and-away case
-- (schedule generation holds the league row lock, so the check is not racing another insert).
create unique index if not exists uq_matchup_home on schedule_matchups (schedule_id, home) where home is not null;
create unique index if not exists uq_matchup_away on schedule_matchups (schedule_id, away) where away is not null;

alter table schedule_matchups
    drop constraint if exists chk_matchup_distinct_teams,
    add constraint chk_matchup_distinct_teams check (home is null or away is null or home <> away);

create or replace function schedule_matchups_team_once() returns trigger as
$$
begin
    if exists (select 1
               from schedule_matchups m
               where m.schedule_id = new.schedule_id
                 and m.matchup_id is distinct from new.matchup_id
                 and ((new.home is not null and (m.home = new.home or m.away = new.home))
                   or (new.away is not null and (m.home = new.away or m.away = new.away)))) then
        raise exception 'a team can only play once per schedule week' using errcode = '23505';
    end if;
    return new;
end;
$$ language plpgsql;

drop trigger if exists trg_schedule_matchups_team_once on schedule_matchups;
create trigger trg_schedule_matchups_team_once
    before insert or update of home, away, schedule_id
    on schedule_matchups
    for each row
execute function schedule_matchups_team_once();

-- The lineup for one team for one week. Keyed by team (not by fantasy_rosters.id), because trades keep a roster
-- row's id and move it to another team. For native leagues the current week's rows are the lineup;
-- fantasy_rosters.is_starter is kept as a mirror of them so existing reads keep working.
create table if not exists fantasy_lineup_weekly
(
    team_id    uuid        not null,
    season     int         not null,
    week       int         not null,
    player_id  uuid,
    def_id     uuid,
    is_starter boolean     not null,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    constraint fk_lineup_weekly_team
        foreign key (team_id) references fantasy_team_info (user_team_id) on delete cascade,
    constraint fk_lineup_weekly_player
        foreign key (player_id) references nfl_player_info (player_id),
    constraint fk_lineup_weekly_def
        foreign key (def_id) references nfl_defenses (def_id),
    constraint chk_lineup_weekly_one_asset
        check ((player_id is null) <> (def_id is null)),
    constraint chk_lineup_weekly_week
        check (week between 1 and 18)
);

create unique index if not exists uq_lineup_weekly_player
    on fantasy_lineup_weekly (team_id, season, week, player_id) where player_id is not null;
create unique index if not exists uq_lineup_weekly_def
    on fantasy_lineup_weekly (team_id, season, week, def_id) where def_id is not null;
create index if not exists ix_lineup_weekly_team_week
    on fantasy_lineup_weekly (team_id, season, week);
