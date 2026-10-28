-- The NFL team each asset plays for. Players: nfl_player_info.team_key; defenses: nfl_defenses.team_abbr.
-- A player with no team (free agent, retired) is left out: there is no game to lock him.
SELECT p.player_id AS player_id, NULL::uuid AS def_id, p.team_key AS nfl_team
FROM nfl_player_info p
WHERE p.player_id IN (:playerIds) AND p.team_key IS NOT NULL
UNION ALL
SELECT NULL::uuid, d.def_id, d.team_abbr
FROM nfl_defenses d
WHERE d.def_id IN (:defIds)
