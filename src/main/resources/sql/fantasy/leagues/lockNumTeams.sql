-- Serializes concurrent joins-by-code for one league so two users can't both take the last slot.
SELECT num_teams FROM fantasy_leagues WHERE league_id = ? FOR UPDATE
