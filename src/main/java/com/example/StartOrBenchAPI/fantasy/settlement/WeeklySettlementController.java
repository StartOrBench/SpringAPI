package com.example.StartOrBenchAPI.fantasy.settlement;

import com.example.StartOrBenchAPI.fantasy.settlement.dto.SettleRequest;
import com.example.StartOrBenchAPI.fantasy.settlement.dto.SettleResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Handles the weekly settlement call from the Python pipeline. SERVICE role only, enforced in SecurityConfig; there is
 * no user principal here and none is read (the SERVICE principal is not a UUID).
 */
@RestController
@RequestMapping("/fantasy/leagues/weekly")
public class WeeklySettlementController {
    private final WeeklySettlementService service;

    public WeeklySettlementController(WeeklySettlementService service) {
        this.service = service;
    }

    /**
     * POST /fantasy/leagues/weekly/settle — scores and advances every native league waiting on {season, week}.
     * 200 with settled/skipped lists (both empty when no league is waiting), 400 invalid body, 403 not a SERVICE token.
     */
    @PostMapping("/settle")
    public SettleResponse settle(@Valid @RequestBody SettleRequest request) {
        return service.settleWeek(request.season(), request.week());
    }
}
