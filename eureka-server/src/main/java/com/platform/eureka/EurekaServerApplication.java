package com.platform.eureka;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

/**
 * Standalone Eureka service registry: the discovery server every other platform service registers
 * with at startup and consults for instance lookups.
 *
 * <p>Runs as a single-node registry — the client neither registers with nor fetches from itself
 * (see {@code application.yml}) — and serves its dashboard at the root path. Booted through {@link
 * #main(String[])}; the entry point is deliberately the standard Spring Boot one-liner.
 */
@SpringBootApplication
@EnableEurekaServer
public class EurekaServerApplication {

  /**
   * Starts the registry: boots the Spring context, which {@code @EnableEurekaServer} turns into a
   * Eureka server, and serves it on the configured port (8761 in {@code application.yml}).
   *
   * @param args command-line arguments passed through to Spring Boot
   */
  public static void main(String[] args) {
    SpringApplication.run(EurekaServerApplication.class, args);
  }
}
