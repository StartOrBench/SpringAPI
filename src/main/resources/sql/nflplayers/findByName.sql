-- A player can have more than one historical row (one per ESPN injury_id); only the most
-- recently updated one reflects their current status.
WITH latest_injury AS (
    SELECT DISTINCT ON (player_id) player_id, status AS injury_status
    FROM nfl_player_injuries
    ORDER BY player_id, updated_at DESC
)
SELECT
  p.player_id, p.sleeper_id, p.team_key, p.number, p.first_name, p.last_name, p.full_name,
  p.position, p.pos_category, p.active, p.status, p.height, p.weight, p.birthdate,
  p.experience, p.headshot_url, li.injury_status
FROM nfl_player_info p
LEFT JOIN latest_injury li ON li.player_id = p.player_id
WHERE p.full_name ILIKE ?
