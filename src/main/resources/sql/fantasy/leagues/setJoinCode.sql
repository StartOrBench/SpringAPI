UPDATE fantasy_leagues
SET join_code = ?,
    updated_at = now()
WHERE league_id = ?
