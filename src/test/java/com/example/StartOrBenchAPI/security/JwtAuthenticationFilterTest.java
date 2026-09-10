package com.example.StartOrBenchAPI.security;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock private JwtUtil jwtUtil;
    @Mock private Claims claims;
    @Mock private FilterChain filterChain;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void filter_databaseRole_addsSpringRolePrefix() throws Exception {
        when(jwtUtil.validateToken("app.jwt.token")).thenReturn(true);
        when(jwtUtil.getClaims("app.jwt.token")).thenReturn(claims);
        when(claims.getSubject()).thenReturn("00000000-0000-0000-0000-000000000001");
        when(claims.get("roles", List.class)).thenReturn(List.of("USER"));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer app.jwt.token");

        new JwtAuthenticationFilter(jwtUtil).doFilter(
                request, new MockHttpServletResponse(), filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities())
                .extracting("authority")
                .containsExactly("ROLE_USER");
    }

    @Test
    void filter_alreadyPrefixedRole_doesNotDoublePrefix() throws Exception {
        when(jwtUtil.validateToken("app.jwt.token")).thenReturn(true);
        when(jwtUtil.getClaims("app.jwt.token")).thenReturn(claims);
        when(claims.getSubject()).thenReturn("00000000-0000-0000-0000-000000000001");
        when(claims.get("roles", List.class)).thenReturn(List.of("ROLE_ADMIN"));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer app.jwt.token");

        new JwtAuthenticationFilter(jwtUtil).doFilter(
                request, new MockHttpServletResponse(), filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities())
                .extracting("authority")
                .containsExactly("ROLE_ADMIN");
    }
}
