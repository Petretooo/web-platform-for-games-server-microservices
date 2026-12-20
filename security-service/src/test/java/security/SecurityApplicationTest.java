package security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.TestPropertySource;

/**
 * Boots the security application context and verifies the core beans are wired.
 *
 * <p>The JDBC/JPA auto-configurations are excluded: the application.yml points at a MySQL
 * database that is not required for the authentication surface, and the module declares no JPA
 * entity, so the datasource is inert here.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(
    properties = {
      "eureka.client.enabled=false",
      "spring.autoconfigure.exclude="
          + "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
          + "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration,"
          + "org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration"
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
      "authApi",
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
