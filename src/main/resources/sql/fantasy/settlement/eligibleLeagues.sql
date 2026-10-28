-- Native leagues whose first unsettled week is this one.
SELECT league_id
FROM fantasy_leagues
WHERE provider = 'SOB' AND status = 'IN_SEASON' AND season = ? AND current_week = ?
ORDER BY league_id
