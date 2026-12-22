package com.platform.security;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * The entry point of the security service: the Spring Boot application booting the authentication
 * surface, the JWT issuance and the security wiring of the platform.
 */
@SpringBootApplication
public class SecurityApplication {

  /**
   * Boots the security service.
   *
   * @param args the command-line arguments passed to the application
   */
  public static void main(String[] args) {

    SpringApplication.run(SecurityApplication.class, args);
  }
}
