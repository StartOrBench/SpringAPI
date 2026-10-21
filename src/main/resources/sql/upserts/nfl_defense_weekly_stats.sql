-- name: upsert_nfl_defense_weekly_stats
insert into nfl_defense_weekly_stats (
    def_id, season, week, opponent_team, points_allowed, yards_allowed, sacks, sack_yards, qb_hits,
    interceptions, fumbles_forced, fumble_recoveries, def_tds, special_teams_tds, safeties, blocked_kicks,
    fantasy_points_ppr
) values (
    :defId, :season, :week, :opponentTeam, :pointsAllowed, :yardsAllowed, :sacks, :sackYards, :qbHits,
    :interceptions, :fumblesForced, :fumbleRecoveries, :defTds, :specialTeamsTds, :safeties, :blockedKicks,
    :fantasyPointsPpr
)
on conflict (def_id, season, week) do update set
    opponent_team = excluded.opponent_team,
    points_allowed = excluded.points_allowed,
    yards_allowed = excluded.yards_allowed,
    sacks = excluded.sacks,
    sack_yards = excluded.sack_yards,
    qb_hits = excluded.qb_hits,
    interceptions = excluded.interceptions,
    fumbles_forced = excluded.fumbles_forced,
    fumble_recoveries = excluded.fumble_recoveries,
    def_tds = excluded.def_tds,
    special_teams_tds = excluded.special_teams_tds,
    safeties = excluded.safeties,
    blocked_kicks = excluded.blocked_kicks,
    fantasy_points_ppr = excluded.fantasy_points_ppr;
