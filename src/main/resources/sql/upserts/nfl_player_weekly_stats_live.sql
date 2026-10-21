-- name: upsert_nfl_player_weekly_stats_live
insert into nfl_player_weekly_stats (
    player_id, season, week, completions, attempts, passing_yards, passing_tds, passing_interceptions, carries,
    rushing_yards, rushing_tds, receptions, targets, receiving_yards, receiving_tds, fumbles_lost_total,
    fg_made, fg_att, fg_missed, pat_made, pat_att, fantasy_points_ppr
) values (
    :playerId, :season, :week, :completions, :attempts, :passingYards, :passingTds, :passingInterceptions,
    :carries, :rushingYards, :rushingTds, :receptions, :targets, :receivingYards, :receivingTds,
    :fumblesLostTotal, :fgMade, :fgAtt, :fgMissed, :patMade, :patAtt, :fantasyPointsPpr
)
on conflict (player_id, season, week) do update set
    completions = excluded.completions,
    attempts = excluded.attempts,
    passing_yards = excluded.passing_yards,
    passing_tds = excluded.passing_tds,
    passing_interceptions = excluded.passing_interceptions,
    carries = excluded.carries,
    rushing_yards = excluded.rushing_yards,
    rushing_tds = excluded.rushing_tds,
    receptions = excluded.receptions,
    targets = excluded.targets,
    receiving_yards = excluded.receiving_yards,
    receiving_tds = excluded.receiving_tds,
    fumbles_lost_total = excluded.fumbles_lost_total,
    fg_made = excluded.fg_made,
    fg_att = excluded.fg_att,
    fg_missed = excluded.fg_missed,
    pat_made = excluded.pat_made,
    pat_att = excluded.pat_att,
    fantasy_points_ppr = excluded.fantasy_points_ppr;
