package com.example.StartOrBenchAPI.serviceauth;

import com.example.StartOrBenchAPI.security.JwtUtil;
import com.example.StartOrBenchAPI.serviceauth.dto.ServiceTokenResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ServiceAuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class ServiceAuthControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private ServiceAuthService service;
    @MockitoBean private JwtUtil jwtUtil;

    @Test
    void exchange_validRequest_returns200WithToken() throws Exception {
        when(service.exchange(1234567890L, "deadbeef"))
                .thenReturn(Optional.of(new ServiceTokenResponse("service.jwt.token", 300000L)));

        mockMvc.perform(post("/service-auth/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"timestamp":1234567890,"signature":"deadbeef"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("service.jwt.token"))
                .andExpect(jsonPath("$.expiresInMs").value(300000));
    }

    @Test
    void exchange_invalidSignature_returns401() throws Exception {
        when(service.exchange(1234567890L, "wrong")).thenReturn(Optional.empty());

        mockMvc.perform(post("/service-auth/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"timestamp":1234567890,"signature":"wrong"}
                                """))
                .andExpect(status().isUnauthorized());
    }
}
