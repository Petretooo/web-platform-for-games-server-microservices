package com.platform.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the platform API gateway: the single front door through which every external
 * request reaches the owning service, with JWT authentication enforced on all REST routes by
 * {@code com.platform.gateway.config.AuthenticationFilter}.
 *
 * <p>Booted through {@link #main(String[])}; the entry point is deliberately the standard Spring
 * Boot one-liner.
 */
@SpringBootApplication
public class ApiGatewayApplication {

  /**
   * Starts the gateway: boots the Spring context, which wires the route table and starts the
   * reactive server on the configured port (8080 in {@code application.yml}).
   *
   * @param args command-line arguments passed through to Spring Boot
   */
  public static void main(String[] args) {
    SpringApplication.run(ApiGatewayApplication.class, args);
  }
}
