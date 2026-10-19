SELECT EXISTS (
    SELECT 1
    FROM fantasy_team_info
    WHERE user_team_id = ?
      AND user_id = ?
)
