package com.example.StartOrBenchAPI.serviceauth;

import com.example.StartOrBenchAPI.security.JwtUtil;
import com.example.StartOrBenchAPI.serviceauth.dto.ServiceTokenResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

/**
 * Verifies the Python stats/ML service's identity via HMAC-signed timestamp (never a static
 * shared-secret header — the raw secret never crosses the wire) and, on success, mints a
 * short-lived JWT scoped to the SERVICE role. The service is not a user: its JWT subject is the
 * fixed string "stats-service", not a users.user_id.
 */
@Service
public class ServiceAuthService {

    private static final Logger log = LoggerFactory.getLogger(ServiceAuthService.class);
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String SERVICE_SUBJECT = "stats-service";
    private static final List<String> SERVICE_ROLES = List.of("SERVICE");

    private final JwtUtil jwtUtil;
    private final String serviceSecret;
    private final long toleranceMs;
    private final long serviceExpirationMs;

    public ServiceAuthService(
            JwtUtil jwtUtil,
            @Value("${service-auth.secret}") String serviceSecret,
            @Value("${service-auth.tolerance-ms}") long toleranceMs,
            @Value("${jwt.service-expiration-ms}") long serviceExpirationMs) {
        this.jwtUtil = jwtUtil;
        this.serviceSecret = serviceSecret;
        this.toleranceMs = toleranceMs;
        this.serviceExpirationMs = serviceExpirationMs;
    }

    /** Verifies the signature and timestamp window, and mints a token on success. */
    public Optional<ServiceTokenResponse> exchange(long timestamp, String signature) {
        if (signature == null || signature.isBlank()) {
            log.warn("Service token exchange rejected: missing signature");
            return Optional.empty();
        }

        long skewMs = Math.abs(System.currentTimeMillis() - timestamp);
        if (skewMs > toleranceMs) {
            log.warn("Service token exchange rejected: timestamp outside tolerance window ({} ms)", skewMs);
            return Optional.empty();
        }

        String expectedSignature;
        try {
            expectedSignature = sign(String.valueOf(timestamp));
        } catch (GeneralSecurityException e) {
            log.error("Service token exchange failed computing HMAC", e);
            return Optional.empty();
        }

        if (!constantTimeEquals(expectedSignature, signature)) {
            log.warn("Service token exchange rejected: signature mismatch");
            return Optional.empty();
        }

        String token = jwtUtil.generateToken(SERVICE_SUBJECT, SERVICE_ROLES, serviceExpirationMs);
        return Optional.of(new ServiceTokenResponse(token, serviceExpirationMs));
    }

    private String sign(String message) throws GeneralSecurityException {
        Mac mac = Mac.getInstance(HMAC_ALGORITHM);
        mac.init(new SecretKeySpec(serviceSecret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
        byte[] raw = mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(raw);
    }

    private boolean constantTimeEquals(String expected, String actual) {
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }
}
