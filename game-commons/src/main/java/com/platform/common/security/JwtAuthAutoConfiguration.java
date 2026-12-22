package com.platform.common.security;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;

/**
 * Auto-registers {@link JwtAuthFilter} in every servlet service that declares the {@value
 * JwtHandshakeAutoConfiguration#JWT_SECRET_PROPERTY} property, binding the verified JWT subject
 * to the security context for REST handlers. Backs off when a service already defines its own
 * filter bean.
 */
@AutoConfiguration(after = JwtHandshakeAutoConfiguration.class)
@ConditionalOnProperty(name = JwtHandshakeAutoConfiguration.JWT_SECRET_PROPERTY)
@ConditionalOnClass(name = "org.springframework.web.servlet.DispatcherServlet")
public class JwtAuthAutoConfiguration {

  @Bean
  public FilterRegistrationBean<JwtAuthFilter> jwtAuthFilter(JwtTokenValidator tokenValidator) {
    FilterRegistrationBean<JwtAuthFilter> registration = new FilterRegistrationBean<>();
    registration.setFilter(new JwtAuthFilter(tokenValidator));
    registration.setOrder(1);
    registration.addUrlPatterns("/*");
    return registration;
  }
}
