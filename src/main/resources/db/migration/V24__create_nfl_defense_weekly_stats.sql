create table if not exists nfl_defense_weekly_stats
(
    def_id uuid,
    season int,
    week int,
    opponent_team text,
    points_allowed int,
    yards_allowed int,
    sacks numeric,
    sack_yards int,
    qb_hits int,
    interceptions int,
    fumbles_forced int,
    fumble_recoveries int,
    def_tds int,
    special_teams_tds int,
    safeties int,
    blocked_kicks int,
    fantasy_points_ppr numeric,

    primary key (def_id, season, week),
    foreign key (def_id) references nfl_defenses (def_id)
);
