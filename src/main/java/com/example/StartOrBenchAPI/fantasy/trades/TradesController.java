package com.example.StartOrBenchAPI.fantasy.trades;

import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/trades")
public class TradesController {

    private final TradesService service;

    public TradesController(TradesService service){
        this.service = service;
    }

    @PostMapping("/request/{leagueId}")
    public ResponseEntity<FantasyLeagueDto> requestTrade(@PathVariable Integer leagueId)
    {
        // TODO
        return null;
    }


}
