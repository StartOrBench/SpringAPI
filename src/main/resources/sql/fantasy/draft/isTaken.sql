-- Taken = already picked in this draft, or already on any roster in the league.
SELECT EXISTS (
        SELECT 1 FROM draft_picks
        WHERE draft_id = :draftId
          AND ((CAST(:playerId AS uuid) IS NOT NULL AND player_id = CAST(:playerId AS uuid))
            OR (CAST(:defId AS uuid) IS NOT NULL AND def_id = CAST(:defId AS uuid)))
    ) OR EXISTS (
        SELECT 1 FROM fantasy_rosters r
        JOIN fantasy_team_info t ON t.user_team_id = r.roster_id
        WHERE t.league_id = :leagueId
          AND ((CAST(:playerId AS uuid) IS NOT NULL AND r.player_id = CAST(:playerId AS uuid))
            OR (CAST(:defId AS uuid) IS NOT NULL AND r.def_id = CAST(:defId AS uuid)))
    )
