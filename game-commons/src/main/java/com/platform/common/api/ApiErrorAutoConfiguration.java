package com.platform.common.api;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;

/**
 * Registers the platform's REST error model (API-02): the
 * {@link RequestIdFilter} assigning every request a correlation id and
 * the {@link ApiExceptionHandler} mapping every controller exception
 * to a {@code ProblemDetail}. Services depending on game-commons get
 * both automatically; security-service, which does not depend on it,
 * carries equivalent local copies.
 */
@AutoConfiguration
public class ApiErrorAutoConfiguration {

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
