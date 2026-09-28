package com.example.StartOrBenchAPI.serviceauth;

import com.example.StartOrBenchAPI.serviceauth.dto.ServiceTokenRequest;
import com.example.StartOrBenchAPI.serviceauth.dto.ServiceTokenResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Handles HTTP requests for the Python stats/ML service's token exchange. */
@RestController
public class ServiceAuthController {

    private final ServiceAuthService service;

    public ServiceAuthController(ServiceAuthService service) {
        this.service = service;
    }

    /**
     * POST /service-auth/token — exchanges an HMAC-signed timestamp for a short-lived SERVICE-role
     * JWT. Returns 200 with the token, or 401 if the signature is invalid or the timestamp is stale.
     */
    @PostMapping("/service-auth/token")
    public ResponseEntity<ServiceTokenResponse> exchange(@RequestBody ServiceTokenRequest body) {
        return service.exchange(body.timestamp(), body.signature())
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.status(401).build());
    }
}
