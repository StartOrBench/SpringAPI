-- A commissioner-shareable code that lets anyone holding it join the league immediately
-- (no per-invitee approval step, unlike league_invites). Null until the commissioner generates one.
alter table fantasy_leagues add column join_code varchar(10);

create unique index if not exists uq_league_join_code
    on fantasy_leagues (join_code) where join_code is not null;
