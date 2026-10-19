UPDATE draft_picks
SET player_id = CAST(:playerId AS uuid),
    def_id    = CAST(:defId AS uuid),
    picked_by = :pickedBy,
    picked_at = now()
WHERE draft_id = :draftId AND pick_no = :pickNo
