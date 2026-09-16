create table if not exists nfl_scoreboard(
                                             gameid bigint primary key,
                                             season int not null,
                                             week int not null,
                                             game_datetime timestamptz not null,
                                             game_state varchar(5) not null, -- {pre, in, post}
                                             game_status varchar(30) not null, -- {STATUS_SCHEDULED, STATUS_IN_PROGRESS, STATUS_HALFTIME, STATUS_END_PERIOD, STATUS_FINAL, STATUS_FINAL, plus disruption cases like STATUS_POSTPONED, STATUS_CANCELED, STATUS_DELAYED, STATUS_SUSPENDED}
                                             period int not null, -- {1, 2, 3, 4, 5 (overtime)}
                                             gameclock varchar(5) not null,
                                             home_team varchar(3) not null,
                                             home_score int not null,
                                             away_team varchar(3) not null,
                                             away_score int not null
);