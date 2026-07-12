SELECT
  team_key, team_id, city, nickname, full_name,
  conference, division, bye_week,
  head_coach, off_coord, def_coord, st_coord,
  off_scheme, def_scheme,
  color1, color2, color3, color4,
  logo_url
FROM nfl_team_info
WHERE team_key = ?
