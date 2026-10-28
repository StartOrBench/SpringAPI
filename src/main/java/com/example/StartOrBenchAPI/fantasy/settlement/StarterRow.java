package com.example.StartOrBenchAPI.fantasy.settlement;

import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.util.UUID;

/** One starter of one team for the week, with the stats to score and the flags that say whether they are final. */
record StarterRow(
        UUID teamId,
        UUID playerId,
        UUID defId,
        String position,
        boolean hasGame,
        boolean hasPlayerRow,
        boolean playerFinal,
        BigDecimal fantasyPointsPpr,
        Integer receptions,
        int fgUnder40,
        int fg40To49,
        int fg50Plus,
        int fgMissed,
        int patMade,
        boolean hasDefRow,
        BigDecimal defPoints,
        boolean teamFinalLoaded
) {
    static final RowMapper<StarterRow> ROW_MAPPER = (rs, i) -> new StarterRow(
            rs.getObject("team_id", UUID.class),
            rs.getObject("player_id", UUID.class),
            rs.getObject("def_id", UUID.class),
            rs.getString("position"),
            rs.getBoolean("has_game"),
            rs.getBoolean("has_player_row"),
            rs.getBoolean("player_final"),
            rs.getBigDecimal("fantasy_points_ppr"),
            rs.getObject("receptions", Integer.class),
            rs.getInt("fg_under_40"),
            rs.getInt("fg_40_49"),
            rs.getInt("fg_50_plus"),
            rs.getInt("fg_missed"),
            rs.getInt("pat_made"),
            rs.getBoolean("has_def_row"),
            rs.getBigDecimal("def_points"),
            rs.getBoolean("team_final_loaded"));

    /**
     * True if this starter's stats can be scored now. A bye is final (0 points). A defense needs its row. A player
     * with a row needs the final (nflverse) marker; a player with no row is fine only once final stats for their NFL
     * team are in, which means they did not play.
     */
    boolean statsFinal() {
        if (!hasGame) {
            return true;
        }
        if (defId != null) {
            return hasDefRow;
        }
        return hasPlayerRow ? playerFinal : teamFinalLoaded;
    }
}
