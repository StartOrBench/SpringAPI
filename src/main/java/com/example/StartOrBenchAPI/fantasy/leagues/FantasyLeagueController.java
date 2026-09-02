package com.example.StartOrBenchAPI.fantasy.leagues;

import com.example.StartOrBenchAPI.fantasy.leagues.dto.CreateLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.RulesetDto;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** Handles HTTP requests for fantasy league data. */
@RestController
@RequestMapping("/fantasy/leagues")
public class FantasyLeagueController {

    private final FantasyLeagueRepository repo;
    private final LeagueService service;
    public FantasyLeagueController(FantasyLeagueRepository repo, LeagueService service) {
        this.repo = repo;
        this.service = service;
    }

    /** GET /fantasy/leagues/{leagueId} — returns the league, or 404 if not found. */
    @GetMapping("/{leagueId}")
    public ResponseEntity<FantasyLeagueDto> getById(@PathVariable Long leagueId) {
        return repo.findById(leagueId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // Create New League
    @PostMapping("/create")
    public ResponseEntity<FantasyLeagueDto> createNewFantasyLeague(
            @AuthenticationPrincipal String commissionerId,
            @Valid @RequestBody CreateLeagueDto request){

        UUID commissionerUUID = UUID.fromString(commissionerId);

        return service.createNewLeague(commissionerUUID, request)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.internalServerError().build());
    }

    // Update League Information
    //  this needs to be split into multiple options
    //  i.e. update approval of a league player, delete / remove a player from a league
    //  with proper permission scopes
   @PutMapping("/update/{leagueId}")
   public ResponseEntity<FantasyLeagueDto> updateFantasyLeague(@PathVariable Integer leagueId, @RequestBody RulesetDto ruleset){
       //TODO
        return null;
   }

    // invite player to League
    // this must go through service layer and send out responses to all players on league for approval ( if flagged in rules )
    @PutMapping("/invite/{leagueId}")
    public ResponseEntity<FantasyLeagueDto> invitePlayerToLeague(@PathVariable Integer leagueId, @RequestBody String newUserEmail){
        //TODO
        return null;
    }

    // owner permission
    @DeleteMapping("/{leagueId}")
    public ResponseEntity<FantasyLeagueDto> deleteFantasyLeague(@PathVariable Integer leagueId){
        //TODO
        return null;
    }

}
