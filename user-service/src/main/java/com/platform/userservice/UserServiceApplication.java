package com.platform.userservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the user service: the account backend of the platform, owning users and their
 * roles in MySQL and registering itself with Eureka.
 */
@SpringBootApplication
public class UserServiceApplication {

  /**
   * Boots the user service.
   *
   * @param args command-line arguments handed to Spring Boot
   */
  public static void main(String[] args) {
    SpringApplication.run(UserServiceApplication.class, args);
  }
}
