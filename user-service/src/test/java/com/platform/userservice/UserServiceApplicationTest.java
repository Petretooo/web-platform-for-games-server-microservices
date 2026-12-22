package com.platform.userservice;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.userservice.repository.user.UserRepository;
import com.platform.userservice.service.user.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Boots the user application context and verifies the core beans are wired.
 *
 * <p>The run is hermetic: the JDBC/JPA auto-configurations are excluded (Boot 4 package names)
 * because the application.yml points at a MySQL database that is not up in the test environment,
 * and the JPA repository the service needs is mocked. Flyway is excluded too:
 * spring-boot-starter-flyway would otherwise run migrations against the absent MySQL.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(
    properties = {
      "platform.app.jwtSecret=test-only-jwt-secret-0123456789abcdef0123456789abcdef",
      "eureka.client.enabled=false",
      "spring.autoconfigure.exclude="
          + "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
          + "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
          + "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration,"
          + "org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration"
    })
class UserServiceApplicationTest {

  @MockitoBean private UserRepository userRepository;

  @Autowired private UserService userService;

  @Autowired private ApplicationContext applicationContext;

  @Test
  void testApplicationContextStarts() {

    assertThat(applicationContext).isNotNull();
  }

  @Test
  void testCoreBeansAreWired() {

    assertThat(userService).isNotNull();
    assertThat(applicationContext.containsBean("userServiceImpl")).isTrue();
  }
}
