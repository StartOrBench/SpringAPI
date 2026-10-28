package com.example.StartOrBenchAPI.fantasy.season;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Starts the season after the transaction that made the last draft pick has committed. If generation fails the pick
 * stays (the league remains DRAFT_COMPLETE), a commissioner-only event says why, and the commissioner or an admin
 * can retry through the season/generate endpoint.
 */
@Component
public class SeasonStartListener {
    private static final Logger log = LoggerFactory.getLogger(SeasonStartListener.class);

    private final ScheduleService scheduleService;

    public SeasonStartListener(ScheduleService scheduleService) {
        this.scheduleService = scheduleService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDraftCompleted(DraftCompletedEvent event) {
        try {
            scheduleService.generate(event.leagueId(), null);
        } catch (Exception e) {
            log.error("Schedule generation failed for league {}", event.leagueId(), e);
            try {
                scheduleService.recordFailure(event.leagueId(), summarize(e));
            } catch (Exception recordingFailed) {
                log.error("Could not record the schedule failure for league {}", event.leagueId(), recordingFailed);
            }
        }
    }

    private static String summarize(Exception e) {
        String message = e.getMessage() == null ? "" : ": " + e.getMessage();
        String text = e.getClass().getSimpleName() + message;
        return text.length() > 300 ? text.substring(0, 300) : text;
    }
}
