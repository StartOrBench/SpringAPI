-- name: upsert_nfl_player_info
-- New players get the full row; existing players only change team, status and active.
insert into nfl_player_info (player_id, team_key, number, first_name, last_name, full_name, position, pos_category,
                             active, status, height, weight, birthdate, experience, headshot_url, college,
                             draft_yr, draft_rd, draft_pick, draft_team)
    values ((select player_id from nfl_player_id_link where gsis_id = :gsisId),
            :teamKey, :number, :firstName, :lastName, :fullName, :position, :posCategory,
            :active, :status, :height, :weight, :birthdate, :experience, :headshotUrl, :college,
            :draftYr, :draftRd, :draftPick, :draftTeam)
    on conflict (player_id) do update set
        team_key   = excluded.team_key,
        status     = excluded.status,
        active     = excluded.active,
        updated_at = now()
    where nfl_player_info.team_key is distinct from excluded.team_key
       or nfl_player_info.status is distinct from excluded.status
       or nfl_player_info.active is distinct from excluded.active;
