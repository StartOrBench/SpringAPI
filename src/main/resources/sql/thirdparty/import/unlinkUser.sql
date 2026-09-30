-- League import, step 3: clear the user's link in this league before re-linking, in case they now own a
-- different team (uq_user_league allows one team per user per league). upsertTeam sets it again.
update fantasy_team_info set user_id = null where league_id = :leagueId and user_id = :userId;
