package com.platform.common.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

/**
 * Auto-registers the shared JWT validator in every service that declares the {@value
 * #JWT_SECRET_PROPERTY} property (all four STOMP services do), so no per-service component
 * scanning or duplicated configuration classes are needed. The validator authenticates STOMP
 * CONNECT frames (SEC-09); the HTTP handshake itself is unauthenticated.
 *
 * <p>Registered via {@code
 * META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}.
 */
@AutoConfiguration
@ConditionalOnProperty(name = JwtHandshakeAutoConfiguration.JWT_SECRET_PROPERTY)
public class JwtHandshakeAutoConfiguration {

  /**
   * Configuration property carrying the platform's JWT signing secret.
   */
  public static final String JWT_SECRET_PROPERTY = "platform.app.jwtSecret";

  /**
   * Compile-time {@code @Value} placeholder for the signing-secret property, derived from {@link
   * #JWT_SECRET_PROPERTY}; keeps the property name in a single source of truth.
   */
  private static final String JWT_SECRET_PLACEHOLDER = "${" + JWT_SECRET_PROPERTY + "}";

  /**
   * Builds the JWT validator from the configured signing secret. The secret is validated here (at
   * startup) rather than on the first handshake.
   *
   * @param jwtSecret the platform JWT signing secret
   * @return validator bound to that secret
   */
  @Bean
  public JwtTokenValidator jwtTokenValidator(@Value(JWT_SECRET_PLACEHOLDER) String jwtSecret) {
    return new JwtTokenValidator(jwtSecret);
  }
}
