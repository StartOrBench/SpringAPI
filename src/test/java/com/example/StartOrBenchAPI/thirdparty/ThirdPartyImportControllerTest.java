package com.example.StartOrBenchAPI.thirdparty;

import com.example.StartOrBenchAPI.security.JwtUtil;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportRequestDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportResultDto;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ThirdPartyImportController.class)
@AutoConfigureMockMvc(addFilters = false)
class ThirdPartyImportControllerTest {

    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final String SLEEPER_BODY = """
            {"provider": "sleeper", "sleeperUsername": "zang173"}""";
    private static final String ESPN_BODY = """
            {"provider": "espn", "espnLeagueId": 886531664, "swid": "{ABC-DEF}", "espnS2": "secret-s2-cookie"}""";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ThirdPartyImportService service;

    @MockitoBean
    private JwtUtil jwtUtil;

    @AfterEach
    void clearAuth() {
        SecurityContextHolder.clearContext();
    }

    private ResultActions postImport(String body) throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(USER_ID.toString(), null));
        return mockMvc.perform(post("/import").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void importAccount_sleeper_returns200WithCounts() throws Exception {
        when(service.importAccount(eq(USER_ID), any())).thenReturn(new ImportResultDto(2, 0));

        postImport(SLEEPER_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leaguesImported").value(2))
                .andExpect(jsonPath("$.leaguesSkipped").value(0));

        verify(service).importAccount(USER_ID, new ImportRequestDto("sleeper", "zang173", null, null, null));
    }

    @Test
    void importAccount_espn_passesLeagueIdAndCookies_andNeverEchoesThem() throws Exception {
        when(service.importAccount(eq(USER_ID), any())).thenReturn(new ImportResultDto(1, 0));

        postImport(ESPN_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leaguesImported").value(1))
                .andExpect(content().string(not(containsString("secret-s2-cookie"))))
                .andExpect(content().string(not(containsString("ABC-DEF"))));

        verify(service).importAccount(USER_ID, new ImportRequestDto("espn", null, 886531664L, "{ABC-DEF}", "secret-s2-cookie"));
    }

    @Test
    void importAccount_missingProvider_returns400WithMessageWithoutCallingService() throws Exception {
        postImport("{\"sleeperUsername\": \"zang173\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("provider is required"));

        verifyNoInteractions(service);
    }

    @Test
    void importAccount_malformedOrEmptyBody_returns400WithMessage() throws Exception {
        // handled here rather than by Spring's /error page, which production security answers with 403
        postImport("{not json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Request body must be JSON."));
        postImport("")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Request body must be JSON."));

        verifyNoInteractions(service);
    }

    @Test
    void importAccount_notLoggedIn_returns401() throws Exception {
        mockMvc.perform(post("/import").contentType(MediaType.APPLICATION_JSON).content(SLEEPER_BODY))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(service);
    }

    @Test
    void importAccount_invalidRequest_returns400WithMessage() throws Exception {
        when(service.importAccount(eq(USER_ID), any())).thenThrow(new IllegalArgumentException("ESPN league id is required"));

        postImport(ESPN_BODY)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("ESPN league id is required"));
    }

    @Test
    void importAccount_badEspnCookies_returns400WithMessage_andNoCookieInBody() throws Exception {
        when(service.importAccount(eq(USER_ID), any()))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "ESPN rejected the credentials, or they can't access league 886531664"));

        postImport(ESPN_BODY)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("ESPN rejected the credentials")))
                .andExpect(content().string(not(containsString("secret-s2-cookie"))));
    }

    @Test
    void importAccount_unknownSleeperUser_returns404WithMessage() throws Exception {
        when(service.importAccount(eq(USER_ID), any())).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "No Sleeper user named zang173"));

        postImport(SLEEPER_BODY)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("No Sleeper user named zang173"));
    }

    @Test
    void importAccount_accountLinkedToAnotherUser_returns409() throws Exception {
        when(service.importAccount(eq(USER_ID), any())).thenThrow(new DuplicateKeyException("duplicate key value violates uq"));

        postImport(SLEEPER_BODY)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("This account is already linked to another user."))
                // the database's own message stays server-side
                .andExpect(content().string(not(containsString("violates"))));
    }

    @Test
    void importAccount_providerDown_returns502WithoutInternalDetail() throws Exception {
        when(service.importAccount(eq(USER_ID), any())).thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "Sleeper couldn't be reached. Try again in a few minutes.", new ResourceAccessException("Read timed out")));

        postImport(SLEEPER_BODY)
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.error").value("Sleeper couldn't be reached. Try again in a few minutes."))
                .andExpect(content().string(not(containsString("timed out"))));
    }
}
