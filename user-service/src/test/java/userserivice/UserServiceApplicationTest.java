package userserivice;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import userserivice.repository.user.UserRepository;
import userserivice.service.user.UserService;

/**
 * Boots the production user application on a random port with Eureka disabled to prove the real
 * configuration — MySQL datasource, Flyway migrations, JPA entities and the service wiring —
 * assembles cleanly.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "eureka.client.enabled=false")
class UserServiceApplicationTest {

  @Autowired private UserService userService;

  @Autowired private UserRepository userRepository;

  @Test
  void testApplicationContextAssemblesTheUserWiring() {

    assertThat(userService).isNotNull();
    assertThat(userRepository).isNotNull();
  }
}
