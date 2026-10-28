UPDATE schedule_matchups
SET home_points = ?, away_points = ?, result = ?, settled_at = now()
WHERE matchup_id = ? AND settled_at IS NULL
