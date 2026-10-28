-- The schedule exists: the season is on, and the first unsettled week is the first scheduled week.
UPDATE fantasy_leagues
SET status = 'IN_SEASON', num_weeks = ?, start_week = ?, current_week = ?, updated_at = now()
WHERE league_id = ?
