UPDATE fantasy_leagues
SET status = ?, updated_at = now()
WHERE league_id = ?
