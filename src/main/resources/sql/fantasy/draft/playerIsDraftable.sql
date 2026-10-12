-- Active players at the positions a lineup can use (see RosterConfig); defenses are handled separately.
SELECT EXISTS (
    SELECT 1 FROM nfl_player_info
    WHERE player_id = ?
      AND active = true
      AND position IN ('QB', 'RB', 'WR', 'TE', 'K')
)
