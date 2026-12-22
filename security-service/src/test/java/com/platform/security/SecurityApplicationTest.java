package com.platform.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.TestPropertySource;

/**
 * Boots the security application context and verifies the core beans are wired.
 *
 * <p>No persistence auto-configurations are needed: this module declares no JPA entity or
 * repository and opens no datasource (MIG-01 removed the unused data-jpa/MySQL/Postgres
 * dependencies), so the context boots hermetically with only Eureka disabled.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(
    properties = {
      "eureka.client.enabled=false",
      // SEC-05: no committed secret default remains; tests inject their own.
      "platform.app.jwtSecret=test-only-jwt-secret-0123456789abcdef0123456789abcdef"
    })
class SecurityApplicationTest {

  @Autowired private ApplicationContext applicationContext;

  @Test
  void testApplicationContextStarts() {

    assertThat(applicationContext).isNotNull();
  }

  @Test
  void testCoreBeansAreWired() {

    String[] expectedBeanNames = {
      "authController",
      "authServiceImpl",
      "webSecurityConfig",
      "userServiceClientConfig",
      "jwtProvider",
      "jwtAuthEntryPoint",
      "userDetailsServiceImpl",
      "sessionSecurityContextRepository"
    };

    for (String beanName : expectedBeanNames) {
      assertThat(applicationContext.containsBean(beanName)).isTrue();
    }
  }
}
