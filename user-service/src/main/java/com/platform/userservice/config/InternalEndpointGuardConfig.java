package com.platform.userservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registers {@link InternalEndpointGuardFilter} only on the internal credential endpoints, so
 * public user lookups stay open while password-hash endpoints require the service credential.
 */
@Configuration
public class InternalEndpointGuardConfig {

  /**
   * Creates the guard for the internal credential endpoints.
   *
   * @param internalServiceSecret the shared secret only trusted services present
   * @return the filter registration scoped to {@code /api/v1/internal/users/**}
   */
  @Bean
  public FilterRegistrationBean<InternalEndpointGuardFilter> internalEndpointGuardFilter(
      @Value("${platform.app.internalServiceSecret:}") String internalServiceSecret) {
    FilterRegistrationBean<InternalEndpointGuardFilter> registration =
        new FilterRegistrationBean<>();
    registration.setFilter(new InternalEndpointGuardFilter(internalServiceSecret));
    registration.addUrlPatterns(
        "/api/v1/internal/users/*", "/api/v1/internal/users", "/api/v1/users/*", "/api/v1/users");
    registration.setOrder(1);
    return registration;
  }
}
