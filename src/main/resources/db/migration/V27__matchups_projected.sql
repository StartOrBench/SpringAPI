alter table schedule_matchups
    add column if not exists home_projected numeric,
    add column if not exists away_projected numeric;