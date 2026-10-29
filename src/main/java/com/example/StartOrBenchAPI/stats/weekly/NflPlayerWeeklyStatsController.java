package com.example.StartOrBenchAPI.stats.weekly;

import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerLivePointsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerPointsTrendDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyLiveStatsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyStatsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflWeeklyStatsSimplifiedDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.RecentWeeklyStatsDto;
import com.example.StartOrBenchAPI.nflplayers.enums.NflPosition;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Handles HTTP requests for NFL player weekly stats. */
@RestController
@RequestMapping("/stats/weekly")
public class NflPlayerWeeklyStatsController {
    private static final int MAX_RECENT_WEEKS = 8;

    private final NflPlayerWeeklyStatsRepository repo;
    private final NflPlayerWeeklyStatsService service;

    public NflPlayerWeeklyStatsController(NflPlayerWeeklyStatsRepository repo, NflPlayerWeeklyStatsService service){
        this.repo = repo;
        this.service = service;
    }

    /** POST /stats/weekly/final/batch — upserts final weekly player rows from the nightly stats job. Body is a bare
     * JSON array (snake_case keys). Returns the number of rows written, or 400 if the list is empty, a row is
     * missing a key, or a player doesn't exist. SERVICE role only (SecurityConfig).
     */
    @PostMapping("/final/batch")
    public ResponseEntity<Integer> postFinalStatsBatch(@RequestBody @NotEmpty List<@Valid NflPlayerWeeklyStatsDto> rows) {
        try {
            return ResponseEntity.ok(service.upsertStats(rows));
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    /** POST /stats/weekly/live/batch — upserts live box-score rows from the game-day job. Only the live columns
     * change on an existing row, so the nightly final's other columns survive. Same responses as the final route.
     */
    @PostMapping("/live/batch")
    public ResponseEntity<Integer> postLiveStatsBatch(@RequestBody @NotEmpty List<@Valid NflPlayerWeeklyLiveStatsDto> rows) {
        try {
            return ResponseEntity.ok(service.upsertLiveStats(rows));
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    /** GET  /stats/weekly/{week}/top_five — returns the top 5 fantasy performers for the given week. */
    @GetMapping("/{week}/top_five")
    public ResponseEntity<List<NflWeeklyStatsSimplifiedDto>> topFiveByWeek(@PathVariable int week){
        try{
            List<NflWeeklyStatsSimplifiedDto> topPlayers = repo.topFivePerformers(week);

            if(topPlayers.isEmpty()){
                return ResponseEntity.noContent().build();
            }
            else{
                return ResponseEntity.ok(topPlayers);
            }
        }catch(IllegalArgumentException e){
            return ResponseEntity.badRequest().build();
        }

    }

    /**
     * GET /stats/weekly/trend/{playerId} — every regular-season week of fantasy scoring
     * for a player, oldest week first, or 204 if the player has no weekly rows.
     *
     * The literal `trend` segment takes precedence over the `{week}` variable in
     * the route below it, so this doesn't collide with the per-week lookups.
     */
    @GetMapping("/trend/{playerId}")
    public ResponseEntity<List<NflPlayerPointsTrendDto>> playerPointsTrend(@PathVariable UUID playerId){
        List<NflPlayerPointsTrendDto> trend = repo.getPlayerPointsTrend(playerId);

        if(trend.isEmpty()){
            return ResponseEntity.noContent().build();
        }
        else{
            return ResponseEntity.ok(trend);
        }
    }

    /** GET /stats/weekly/simple/{week}/{playerId} — returns simplified weekly stats for a player, or 404 if not found. */
    @GetMapping("/simple/{week}/{playerId}")
    public ResponseEntity<NflWeeklyStatsSimplifiedDto> simplifiedWeeklyPlayerStats(@PathVariable int week, @PathVariable UUID playerId){

        return repo.getPlayerWeeklyStats(week, playerId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());

    }

    /** GET /stats/weekly/{week}/{playerId} — returns full weekly stats for a player, or 404 if not found. */
    @GetMapping("/{week}/{playerId}")
    public ResponseEntity<NflPlayerWeeklyStatsDto> weeklyPlayerStats(@PathVariable int week, @PathVariable UUID playerId){

        return repo.getPlayerFullWeeklyStats(week, playerId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());

    }

    /**
     * GET /stats/weekly/{season}/recent?beforeWeek={w}&weeks={n}&position={pos} — every finalized REG weekly row of the
     * season for weeks [max(1, w - n), w - 1], with position and fullName joined in, for building rolling features
     * (e.g. the Python ML service). {@code position} is optional (case-insensitive; all positions when omitted).
     * Defaults: weeks=5, at most 8. Returns 200 with the rows, 204 if none (e.g. beforeWeek=1), or 400 if beforeWeek is
     * missing or below 1, weeks is outside 1..8, or the position is unknown. The literal `recent` segment takes
     * precedence over the `{week}` variable in the per-player routes above.
     */
    @GetMapping("/{season}/recent")
    public ResponseEntity<List<RecentWeeklyStatsDto>> recentWeeklyStats(
            @PathVariable int season,
            @RequestParam int beforeWeek,
            @RequestParam(defaultValue = "5") int weeks,
            @RequestParam(required = false) String position
    ) {
        if (beforeWeek < 1 || weeks < 1 || weeks > MAX_RECENT_WEEKS) {
            return ResponseEntity.badRequest().build();
        }
        String pos;
        try {
            pos = position == null ? null : NflPosition.valueOf(position.toUpperCase()).name();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
        List<RecentWeeklyStatsDto> rows = repo.getRecentPlayerWeeklyStats(season, Math.max(1, beforeWeek - weeks), beforeWeek - 1, pos);
        if (rows.isEmpty()) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(rows);
    }

    /**
     * GET /stats/weekly/{season}/{week}/all — returns full weekly stats for every player in the
     * given season/week in one call (e.g. for bulk model-training data pulls), or 204 if none found.
     */
    @GetMapping("/{season}/{week}/all")
    public ResponseEntity<List<NflPlayerWeeklyStatsDto>> allWeeklyPlayerStats(@PathVariable int season, @PathVariable int week) {
        List<NflPlayerWeeklyStatsDto> stats = repo.getAllPlayerWeeklyStats(season, week);

        if (stats.isEmpty()) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(stats);
    }

    /**
     * GET /stats/weekly/{season}/{week}/live-points — {playerId, fantasyPointsPpr} for every player
     * with a row in the given season/week (REG only), for the live ticker's point sum. 204 if none.
     */
    @GetMapping("/{season}/{week}/live-points")
    public ResponseEntity<List<NflPlayerLivePointsDto>> livePoints(@PathVariable int season, @PathVariable int week) {
        List<NflPlayerLivePointsDto> points = repo.getLivePoints(season, week);

        if (points.isEmpty()) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(points);
    }

    /**
     * GET /stats/weekly/{season}/{week}/highest/{pos}?page={page}&size={size}
     * Returns the highest fantasy scorers at a position for one season/week, best first.
     *
     * @param season NFL season
     * @param week   NFL week
     * @param pos    NFL position (e.g. WR, QB, RB) — case-insensitive
     * @param page   Zero-indexed page number (default: 0)
     * @param size   Number of results per page (default: 25, max 100)
     * @return 200 with the page of players, 204 if none, 400 if position/page/size is invalid, 500 on DB error
     */
    @GetMapping("/{season}/{week}/highest/{pos}")
    public ResponseEntity<List<NflWeeklyStatsSimplifiedDto>> simpleWeeklyStatsByPosition(
            @PathVariable int season,
            @PathVariable int week,
            @PathVariable("pos") String position,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        try {
            NflPosition pos = NflPosition.valueOf(position.toUpperCase());

            List<NflWeeklyStatsSimplifiedDto> stats =
                    repo.getPlayerWeeklyStatsByPosition(season, week, pos.name(), page, size);

            if (stats.isEmpty()) {
                return ResponseEntity.noContent().build();
            }
            return ResponseEntity.ok(stats);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        } catch (DataAccessException e) {
            return ResponseEntity.internalServerError().build();
        }
    }
}
