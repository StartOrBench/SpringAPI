package com.example.StartOrBenchAPI.fantasy.leagues;

import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.RulesetDto;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Handles HTTP requests for fantasy league data. */
@RestController
@RequestMapping("/fantasy/leagues")
public class FantasyLeagueController {

    private final FantasyLeagueRepository repo;

    public FantasyLeagueController(FantasyLeagueRepository repo) {
        this.repo = repo;
    }

    /** GET /fantasy/leagues/{leagueId} — returns the league, or 404 if not found. */
    @GetMapping("/{leagueId}")
    public ResponseEntity<FantasyLeagueDto> getById(@PathVariable Integer leagueId) {
        return repo.findById(leagueId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // Create New League
    @PostMapping("/create")
    public ResponseEntity<FantasyLeagueDto> createNewFantasyLeague(@RequestBody String leagueName){
        //TODO
        return null;
    }


    // Update Leauge Information
    //  this needs to be split into multiple options
    //  i.e. update approval of a league player, delete / remove a player from a league
    //  with proper permission scopes
   @PutMapping("/update/{leagueId}")
   public ResponseEntity<FantasyLeagueDto> updateFantasyLeague(@PathVariable Integer leagueId, @RequestBody RulesetDto ruleset){

       //TODO
        return null;
   }

    // invite player to leauge
    // this must go through service layer and send out responses to all players on league for approval ( if flagged in rules )
    @PutMapping("/invite/{leagueId}")
    public ResponseEntity<FantasyLeagueDto> invitePlayerToLegue(@PathVariable Integer leagueId, @RequestBody String newUserEmail){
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
