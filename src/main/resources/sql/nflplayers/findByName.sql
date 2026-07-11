SELECT
  player_id, sleeper_id, team_key, number, first_name, last_name, full_name,
  position, pos_category, active, status, height, weight, birthdate,
  experience, headshot_url
FROM nfl_player_info
WHERE full_name ILIKE ?
