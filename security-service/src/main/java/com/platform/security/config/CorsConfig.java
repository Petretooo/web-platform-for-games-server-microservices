package com.platform.security.config;

import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Explicit CORS for the auth surface (SEC-10): only the configured origins may call it, with
 * Bearer-token auth so credentials are never allowed. The gateway applies the same policy
 * globally; this bean covers direct calls to security-service.
 */
@Configuration
public class CorsConfig {

  /**
   * Builds the CORS configuration source from the configured origins.
   *
   * @param allowedOrigins comma-separated browser origins from {@code platform.app.allowed-origins}
   * @return the CORS configuration source for every path
   */
  @Bean
  public CorsConfigurationSource corsConfigurationSource(
      @Value("${platform.app.allowed-origins:http://localhost:3000}") String allowedOrigins) {

    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOrigins(Arrays.asList(allowedOrigins.split(",")));
    configuration.setAllowedMethods(Arrays.asList("GET", "POST", "DELETE", "OPTIONS"));
    configuration.setAllowedHeaders(Arrays.asList("Authorization", "Content-Type"));
    configuration.setAllowCredentials(false);
    configuration.setMaxAge(3600L);

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", configuration);
    return source;
  }
}
