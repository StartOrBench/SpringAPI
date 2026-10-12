SELECT count(*) FROM draft_picks
WHERE draft_id = ? AND player_id IS NULL AND def_id IS NULL
