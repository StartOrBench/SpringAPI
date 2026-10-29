-- One imported matchup. A null field keeps what's stored, so the live-score and projections jobs never overwrite each
-- other. A decided result (H/A/T) stamps settled_at once. Native leagues' matchups are never touched.
UPDATE schedule_matchups m
SET home_points    = coalesce(CAST(:homePoints AS numeric), m.home_points),
    away_points    = coalesce(CAST(:awayPoints AS numeric), m.away_points),
    home_projected = coalesce(CAST(:homeProjected AS numeric), m.home_projected),
    away_projected = coalesce(CAST(:awayProjected AS numeric), m.away_projected),
    result         = coalesce(CAST(:result AS varchar), m.result),
    settled_at     = CASE WHEN CAST(:result AS varchar) IN ('H', 'A', 'T') THEN coalesce(m.settled_at, now())
                          ELSE m.settled_at END
FROM fantasy_league_schedule s
JOIN fantasy_leagues l ON l.league_id = s.league_id
WHERE m.matchup_id = :matchupId
  AND m.schedule_id = s.schedule_id
  AND l.provider <> 'SOB'
