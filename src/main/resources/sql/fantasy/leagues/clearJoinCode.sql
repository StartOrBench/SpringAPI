UPDATE fantasy_leagues
SET join_code = NULL,
    updated_at = now()
WHERE league_id = ?
