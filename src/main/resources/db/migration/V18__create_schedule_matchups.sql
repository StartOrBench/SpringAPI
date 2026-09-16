create table if not exists schedule_matchups (
                                                 matchup_id bigint generated always as identity primary key,
                                                 schedule_id bigint not null references fantasy_league_schedule(schedule_id),
                                                 home uuid references fantasy_team_info(user_team_id),
                                                 away uuid references fantasy_team_info(user_team_id),
                                                 result varchar(1) not null default 'P', -- H (home wins), A (away wins), T (tie), P (pending)
                                                 constraint chk_result
                                                     check (result in ('H', 'A', 'T', 'P'))
);