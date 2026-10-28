package com.example.StartOrBenchAPI.fantasy.ruleset;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Turns one week's stat line into fantasy points under a league's scoring settings. Pure arithmetic: the caller
 * fetches the stats.
 * <p>
 * Skill players: nflverse's {@code fantasy_points_ppr} is scored at one point per reception, so a league that pays
 * less takes {@code (1 - pointsPerReception) * receptions} back off. Kickers are scored here, because nflverse stores
 * 0 for them: 3 points for a field goal under 40 yards, 4 for 40-49, 5 for 50 or more, 1 per extra point, -1 per
 * missed field goal. Team defenses come with their points already worked out ({@code nfl_defense_weekly_stats}).
 */
@Service
public class ScoringEngine {
    private static final BigDecimal ONE = BigDecimal.ONE;

    /** The stats one starter needs scored. Null numbers count as 0. */
    public record StatLine(
            String position,
            BigDecimal fantasyPointsPpr,
            Integer receptions,
            Integer fgMadeUnder40,
            Integer fgMade40To49,
            Integer fgMade50Plus,
            Integer fgMissed,
            Integer patMade
    ) {
        /** A non-kicker line. */
        public static StatLine skill(String position, BigDecimal fantasyPointsPpr, Integer receptions) {
            return new StatLine(position, fantasyPointsPpr, receptions, null, null, null, null, null);
        }
    }

    /** Points for a player (QB/RB/WR/TE/K) in a league that pays {@code scoring.pointsPerReception} per catch. */
    public BigDecimal playerPoints(StatLine line, ScoringConfig scoring) {
        if (line == null) {
            return BigDecimal.ZERO.setScale(2);
        }
        BigDecimal points;
        if ("K".equals(line.position())) {
            points = BigDecimal.valueOf(3L * n(line.fgMadeUnder40()) + 4L * n(line.fgMade40To49())
                    + 5L * n(line.fgMade50Plus()) + n(line.patMade()) - n(line.fgMissed()));
        } else {
            BigDecimal ppr = BigDecimal.valueOf(scoring.pointsPerReception());
            BigDecimal base = line.fantasyPointsPpr() == null ? BigDecimal.ZERO : line.fantasyPointsPpr();
            points = base.subtract(ONE.subtract(ppr).multiply(BigDecimal.valueOf(n(line.receptions()))));
        }
        return points.setScale(2, RoundingMode.HALF_UP);
    }

    /** Points for a team defense: the stored D/ST total (not affected by the reception setting). */
    public BigDecimal defensePoints(BigDecimal storedFantasyPoints) {
        BigDecimal points = storedFantasyPoints == null ? BigDecimal.ZERO : storedFantasyPoints;
        return points.setScale(2, RoundingMode.HALF_UP);
    }

    private static int n(Integer value) {
        return value == null ? 0 : value;
    }
}
