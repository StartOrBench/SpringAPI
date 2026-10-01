package com.example.StartOrBenchAPI.thirdparty;

import com.example.StartOrBenchAPI.thirdparty.dto.ImportRequestDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportResultDto;
import jakarta.validation.Valid;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.UUID;

/**
 * The "link my Sleeper / ESPN account" button. Errors come back as {"error": "..."} so the form can tell the
 * user what to fix; the messages are ours, and never include the request's cookies.
 */
@RestController
public class ThirdPartyImportController {

    private final ThirdPartyImportService service;

    public ThirdPartyImportController(ThirdPartyImportService service) {
        this.service = service;
    }

    /**
     * POST /import — Sleeper: {"provider":"sleeper","sleeperUsername":"..."} imports every league for the season.
     * ESPN: {"provider":"espn","espnLeagueId":123,"swid":"...","espnS2":"..."} imports that league. Account fields
     * left blank are taken from the user's saved profile.
     */
    @PostMapping("/import")
    public ResponseEntity<ImportResultDto> importAccount(
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody ImportRequestDto request) {
        // production requires a token for this route; the local profile permits everything, so guard anyway
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(service.importAccount(UUID.fromString(userId), request));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException e) {
        return error(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    // Bad bodies are answered here: Spring's default forwards them to /error, which production security
    // doesn't permit, so the client would see a 403 instead of a 400.
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> invalidBody(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(field -> field.getField() + " is required")
                .orElse("Invalid request.");
        return error(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> unreadableBody(HttpMessageNotReadableException e) {
        return error(HttpStatus.BAD_REQUEST, "Request body must be JSON.");
    }

    /** Provider clients throw these with a status and a message that's safe to show the user. */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> providerError(ResponseStatusException e) {
        return error(e.getStatusCode(), e.getReason());
    }

    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<Map<String, String>> alreadyLinked(DuplicateKeyException e) {
        return error(HttpStatus.CONFLICT, "This account is already linked to another user.");
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatusCode status, String message) {
        return ResponseEntity.status(status).body(Map.of("error", message));
    }
}
