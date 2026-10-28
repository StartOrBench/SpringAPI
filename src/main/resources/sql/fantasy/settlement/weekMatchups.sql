-- The week's games, row-locked so a concurrent settle can't write them too.
SELECT m.matchup_id, m.home, m.away
FROM fantasy_league_schedule s
JOIN schedule_matchups m ON m.schedule_id = s.schedule_id
WHERE s.league_id = ? AND s.season = ? AND s.week = ?
ORDER BY m.matchup_id
FOR UPDATE OF m
