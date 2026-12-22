package com.platform.common.security;

import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;

/**
 * Auto-registers {@link InternalServiceGuardFilter} in every service that declares the
 * {@code platform.app.internalServiceSecret} property and a non-empty
 * {@code platform.app.internalGuardPaths} list of comma-separated path patterns.
 */
@AutoConfiguration
@ConditionalOnProperty(name = "platform.app.internalServiceSecret")
public class InternalServiceGuardAutoConfiguration {

  @Bean
  @ConditionalOnExpression("'${platform.app.internalGuardPaths:}'.length() > 0")
  public FilterRegistrationBean<InternalServiceGuardFilter> internalServiceGuardFilter(
      @Value("${platform.app.internalServiceSecret}") String internalServiceSecret,
      @Value("${platform.app.internalGuardPaths:}") String internalGuardPaths) {
    List<String> patterns =
        Arrays.stream(internalGuardPaths.split(","))
            .map(String::trim)
            .filter(pattern -> !pattern.isEmpty())
            .toList();
    FilterRegistrationBean<InternalServiceGuardFilter> registration =
        new FilterRegistrationBean<>();
    registration.setFilter(new InternalServiceGuardFilter(internalServiceSecret, patterns));
    registration.addUrlPatterns("/*");
    registration.setOrder(1);
    return registration;
  }
}
