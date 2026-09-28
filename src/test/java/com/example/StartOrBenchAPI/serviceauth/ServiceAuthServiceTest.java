package com.example.StartOrBenchAPI.serviceauth;

import com.example.StartOrBenchAPI.security.JwtUtil;
import com.example.StartOrBenchAPI.serviceauth.dto.ServiceTokenResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyList;

@ExtendWith(MockitoExtension.class)
class ServiceAuthServiceTest {

    @Mock private JwtUtil jwtUtil;

    private static final String SECRET = "test-service-secret";
    private static final long TOLERANCE_MS = 30_000L;
    private static final long SERVICE_EXPIRATION_MS = 300_000L;

    private ServiceAuthService service;

    @BeforeEach
    void setUp() {
        service = new ServiceAuthService(jwtUtil, SECRET, TOLERANCE_MS, SERVICE_EXPIRATION_MS);
    }

    private String sign(String secret, long timestamp) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] raw = mac.doFinal(String.valueOf(timestamp).getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(raw);
    }

    @Test
    void exchange_validSignatureWithinWindow_returnsServiceToken() throws Exception {
        long now = System.currentTimeMillis();
        String signature = sign(SECRET, now);
        when(jwtUtil.generateToken("stats-service", List.of("SERVICE"), SERVICE_EXPIRATION_MS))
                .thenReturn("service.jwt.token");

        Optional<ServiceTokenResponse> result = service.exchange(now, signature);

        assertThat(result).contains(new ServiceTokenResponse("service.jwt.token", SERVICE_EXPIRATION_MS));
    }

    @Test
    void exchange_wrongSignature_returnsEmptyWithoutMintingToken() {
        long now = System.currentTimeMillis();

        Optional<ServiceTokenResponse> result = service.exchange(now, "not-a-valid-signature");

        assertThat(result).isEmpty();
        verify(jwtUtil, never()).generateToken(anyString(), anyList(), anyLong());
    }

    @Test
    void exchange_signatureForWrongSecret_returnsEmpty() throws Exception {
        long now = System.currentTimeMillis();
        String signature = sign("some-other-secret", now);

        assertThat(service.exchange(now, signature)).isEmpty();
        verify(jwtUtil, never()).generateToken(anyString(), anyList(), anyLong());
    }

    @Test
    void exchange_staleTimestamp_returnsEmptyEvenWithValidSignature() throws Exception {
        long staleTimestamp = System.currentTimeMillis() - TOLERANCE_MS - 5_000L;
        String signature = sign(SECRET, staleTimestamp);

        assertThat(service.exchange(staleTimestamp, signature)).isEmpty();
        verify(jwtUtil, never()).generateToken(anyString(), anyList(), anyLong());
    }

    @Test
    void exchange_missingSignature_returnsEmpty() {
        assertThat(service.exchange(System.currentTimeMillis(), null)).isEmpty();
        assertThat(service.exchange(System.currentTimeMillis(), "  ")).isEmpty();
    }
}
