SELECT min(week) AS first_week, max(week) AS last_week
FROM fantasy_league_schedule
WHERE league_id = ? AND season = ?
