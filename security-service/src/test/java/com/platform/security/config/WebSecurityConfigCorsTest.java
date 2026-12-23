package com.platform.security.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

/**
 * Tests for the explicit CORS configuration (SEC-10): only the configured origins may call the
 * auth surface, with Bearer-token auth so credentials are never allowed.
 */
class WebSecurityConfigCorsTest {

  @Test
  void corsConfigurationRestrictsOriginsAndDisallowsCredentials() {

    CorsConfig config = new CorsConfig();
    CorsConfigurationSource source = config.corsConfigurationSource("http://localhost:3000");
    CorsConfiguration configuration =
        source.getCorsConfiguration(requestWithOrigin("http://localhost:3000"));

    assertThat(configuration).isNotNull();
    assertThat(configuration.getAllowedOrigins()).containsExactly("http://localhost:3000");
    assertThat(configuration.getAllowedOrigins()).doesNotContain("*");
    assertThat(configuration.getAllowedMethods())
        .containsExactly("GET", "POST", "DELETE", "OPTIONS");
    assertThat(configuration.getAllowedHeaders()).containsExactly("Authorization", "Content-Type");
    assertThat(configuration.getAllowCredentials()).isFalse();
    assertThat(configuration.getMaxAge()).isEqualTo(3600L);
  }

  @Test
  void corsConfigurationSplitsCommaSeparatedOrigins() {

    CorsConfig config = new CorsConfig();
    CorsConfigurationSource source =
        config.corsConfigurationSource("http://localhost:3000,https://app.example.com");
    CorsConfiguration configuration =
        source.getCorsConfiguration(requestWithOrigin("http://localhost:3000"));

    assertThat(configuration.getAllowedOrigins())
        .containsExactly("http://localhost:3000", "https://app.example.com");
  }

  private static MockHttpServletRequest requestWithOrigin(String origin) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("Origin", origin);
    return request;
  }
}
