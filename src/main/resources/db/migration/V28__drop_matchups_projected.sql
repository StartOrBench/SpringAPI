-- Projected totals are summed on read from each side's starters (sql/fantasy/season/findMatchups.sql), so V27's
-- stored columns are no longer written or read.
alter table schedule_matchups
    drop column if exists home_projected,
    drop column if exists away_projected;
