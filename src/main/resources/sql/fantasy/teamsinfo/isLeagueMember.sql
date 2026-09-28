SELECT EXISTS (
    SELECT 1
    FROM fantasy_team_info
    WHERE user_id = ?
      AND league_id = ?
)
