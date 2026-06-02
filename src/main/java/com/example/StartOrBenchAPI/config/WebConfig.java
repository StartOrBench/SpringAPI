package com.example.StartOrBenchAPI.config;

import org.springframework.context.annotation.Configuration;

// CORS is configured in SecurityConfig via CorsConfigurationSource so that Spring Security
// handles preflight requests before they reach the MVC layer.
@Configuration
public class WebConfig {
}
