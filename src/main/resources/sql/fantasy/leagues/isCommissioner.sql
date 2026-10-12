SELECT EXISTS (
    SELECT 1
    FROM fantasy_leagues
    WHERE league_id = ?
      AND commissioner_id = ?
)
