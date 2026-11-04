-- The player job stores these two statuses by their nflverse codes, so older rows use the same values.
update nfl_player_info set status = 'PUP', updated_at = now() where status = 'Physically Unable to Perform';
update nfl_player_info set status = 'EXE', updated_at = now() where status = 'Commissioner Exempt List';
