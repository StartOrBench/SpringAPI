package com.example.StartOrBenchAPI.config;

import com.example.StartOrBenchAPI.security.JwtAuthenticationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@Profile("production")
// @EnableMethodSecurity unlocks @PreAuthorize / @PostAuthorize on controller methods.
// With this on, URL rules here handle coarse-grained access (route-level) and
// @PreAuthorize handles fine-grained access (ownership checks, per-resource rules).
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtFilter) {
        this.jwtFilter = jwtFilter;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // Without this, Spring Security's default AuthenticationEntryPoint for a chain
            // with no httpBasic()/formLogin() is Http403ForbiddenEntryPoint — so a missing,
            // malformed, or expired JWT (no Authentication at all) came back as 403, the same
            // status as an authenticated user failing a @PreAuthorize check (e.g. not a member
            // of the league they're trying to trade in). Callers couldn't tell "you're logged
            // out" apart from "you're logged in but not allowed to do that".
            .exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .authorizeHttpRequests(auth -> auth
                // Public — no token required. The ways to obtain a token: user login (password or Google),
                // registering an account to log in with, and the Python service's key exchange. Plus the
                // Swagger docs, left open for dev work. Everything else — NFL data and stats included — needs a
                // valid token (see anyRequest below).
                .requestMatchers(HttpMethod.POST, "/login", "/register", "/oauth/google", "/service-auth/token").permitAll()
                .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()

                // --- Role-scoped rules ---
                //
                // Roles come from the JWT "roles" claim. JwtAuthenticationFilter converts them
                // into GrantedAuthority objects before this filter chain runs.
                // Database roles are stored as USER/ADMIN/SERVICE. The JWT filter adds Spring's
                // ROLE_ prefix when it builds GrantedAuthority objects.
                //
                // hasRole("ADMIN")      → matches authority "ROLE_ADMIN" (Spring prepends ROLE_)
                // hasAuthority("ROLE_ADMIN") → exact string match, use when you store the full prefix
                //
                // Example: only ADMINs can hit any /admin/** route
                // .requestMatchers("/admin/**").hasRole("ADMIN")
                //
                // Example: fantasy write operations require a logged-in USER
                // .requestMatchers(HttpMethod.POST, "/fantasy/**").hasRole("USER")
                // .requestMatchers(HttpMethod.PUT, "/fantasy/**").hasRole("USER")
                // .requestMatchers(HttpMethod.DELETE, "/fantasy/**").hasRole("USER")
                //
                // The Python stats/ML service exchanges an HMAC-signed timestamp for a SERVICE-role
                // token at POST /service-auth/token (see ServiceAuthController/Service), then uses
                // it here — never ADMIN, never a user-ownership check, since it isn't a user.
                .requestMatchers(HttpMethod.PUT, "/stats/projections/**").hasRole("SERVICE")
                // ML SERVICE ONLY: every read the Python stats/ML service makes for its own use lives under /ml-service
                // (see MlServiceController). No Web or user token may reach it; do not add Web/user routes here.
                .requestMatchers("/ml-service/**").hasRole("SERVICE")
                // Third-party league refresh from the Python pipeline (thirdpartyfantasy.py) — each call
                // replaces every roster / standings row it names, so no user may hit these. Same for the live-stats
                // job's scoreboard upserts.
                .requestMatchers(HttpMethod.POST, "/fantasy/rosters/batch", "/fantasy/teams/standings/batch",
                        "/nfl/scoreboard/batch", "/stats/weekly/*/batch", "/stats/season/*/batch",
                        "/stats/weekly/team/*/batch", "/stats/season/team/*/batch",
                        "/stats/weekly/defense/live/batch", "/fantasy/schedule/batch", "/players/batch",
                        "/injuries/batch").hasRole("SERVICE")
                // Imported leagues' matchup points / projections, from the same pipeline.
                .requestMatchers(HttpMethod.PUT, "/fantasy/schedule/matchups/batch").hasRole("SERVICE")
                // Weekly settlement of native leagues, called by the pipeline's settle_week job. It scores and advances
                // every league, so no user (ADMIN included) may hit it.
                .requestMatchers(HttpMethod.POST, "/fantasy/leagues/weekly/settle").hasRole("SERVICE")
                //
                // Everything else requires at least a valid token (any role)
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:3000", "http://localhost:5173", "https://web-production-e227.up.railway.app", "https://startorbench.up.railway.app"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
