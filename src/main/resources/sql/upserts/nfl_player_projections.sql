-- Batch upsert for nfl_player_projected_stats, from the Python stats/ML service.
-- Only overwrites the fields it's given: a row with just projPoints won't clobber an
-- already-recorded actualPoints, and vice versa — lets one endpoint serve both "predict next
-- week" and "record last week's actual outcome" writes.

-- name: upsert_projections
insert into nfl_player_projected_stats (player_id, season, week, proj_points, actual_points)
    values (:playerId, :season, :week, :projPoints, :actualPoints)
    on conflict (player_id, season, week) do update set
        proj_points   = coalesce(excluded.proj_points, nfl_player_projected_stats.proj_points),
        actual_points = coalesce(excluded.actual_points, nfl_player_projected_stats.actual_points);
