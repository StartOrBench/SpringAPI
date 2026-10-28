-- Ordered by (wins + half a win per tie), then points scored, then team id so the order is always the same.
SELECT user_team_id, team_name, wins, losses, ties, tot_points, points_against
FROM fantasy_team_info
WHERE league_id = ?
ORDER BY (wins + 0.5 * ties) DESC, tot_points DESC, user_team_id ASC
