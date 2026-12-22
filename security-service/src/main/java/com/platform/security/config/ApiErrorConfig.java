package com.platform.security.config;

import com.platform.security.api.ApiExceptionHandler;
import com.platform.security.api.RequestIdFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * Registers the platform's REST error model (API-02) for this service:
 * the {@link RequestIdFilter} assigning every request a correlation id
 * and the {@link ApiExceptionHandler} mapping every controller
 * exception to a {@code ProblemDetail}. Local copies, because this
 * service does not depend on game-commons.
 */
@Configuration
public class ApiErrorConfig {

  /**
   * Registers the request-id filter ahead of every other filter so the
   * id is available to security entry points and error handlers.
   *
   * @return the filter registration
   */
  @Bean
  public FilterRegistrationBean<RequestIdFilter> requestIdFilter() {

    FilterRegistrationBean<RequestIdFilter> registration = new FilterRegistrationBean<>();
    registration.setFilter(new RequestIdFilter());
    registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
    return registration;
  }

  /**
   * Registers the shared exception handler.
   *
   * @return the exception handler
   */
  @Bean
  public ApiExceptionHandler apiExceptionHandler() {

    return new ApiExceptionHandler();
  }
}
