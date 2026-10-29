SELECT s.week, m.home, m.matchup_id
FROM schedule_matchups m
JOIN fantasy_league_schedule s ON s.schedule_id = m.schedule_id
WHERE s.league_id = ? AND s.season = ?
