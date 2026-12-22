package com.platform.common.security;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/**
 * Registers the production fail-closed secret guard only when {@code platform.app.env} is
 * {@code production}; local and test runs keep the reproducible development defaults.
 */
@AutoConfiguration
@ConditionalOnProperty(name = "platform.app.env", havingValue = "production")
public class SecretStartupAutoConfiguration {

  @Bean
  public SecretStartupValidator secretStartupValidator(Environment environment) {
    return new SecretStartupValidator(environment);
  }
}
