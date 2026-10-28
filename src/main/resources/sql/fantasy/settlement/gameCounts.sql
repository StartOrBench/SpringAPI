-- A game is final only when it has been played to the end: post, and not postponed/canceled/suspended.
SELECT count(*) AS total,
       count(*) FILTER (WHERE game_state <> 'post'
                           OR game_status IN ('STATUS_POSTPONED', 'STATUS_CANCELED', 'STATUS_SUSPENDED', 'STATUS_DELAYED')) AS unfinished
FROM nfl_scoreboard
WHERE season = ? AND week = ?
