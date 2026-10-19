-- Native (SOB) leagues: only the commissioner. Imported leagues have no commissioner, so any user
-- linked to a team in the league (the importer, via upsertTeam) may delete it.
SELECT EXISTS (
    SELECT 1
    FROM fantasy_leagues l
    WHERE l.league_id = ?
      AND (
            l.commissioner_id = ?
         OR (l.provider <> 'SOB'
             AND EXISTS (SELECT 1 FROM fantasy_team_info t
                         WHERE t.league_id = l.league_id AND t.user_id = ?))
      )
)
