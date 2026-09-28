SELECT EXISTS (
    SELECT 1
    FROM fantasy_team_info mine
    JOIN fantasy_team_info target ON target.league_id = mine.league_id
    WHERE mine.user_id = ?
      AND target.user_team_id = ?
)
