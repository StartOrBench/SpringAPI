create table if not exists fantasy_league_schedule (
                                                       schedule_id bigint generated always as identity primary key,
                                                       league_id int not null references fantasy_leagues(league_id),
                                                       season int not null,
                                                       week int not null,
                                                       unique (league_id, season, week)
);