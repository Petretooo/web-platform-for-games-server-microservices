package com.platform.userservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.platform.userservice.model.User;
import com.platform.userservice.repository.role.RoleRepository;
import com.platform.userservice.repository.user.UserRepository;
import com.platform.userservice.service.user.UserService;
import com.platform.userservice.util.RoleEnum;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Integration tests against a real MySQL container (QA-03): Flyway migrations run, the seeded
 * roles exist, and the service's persistence behavior - server-generated ids, the seeded
 * ROLE_USER, BCrypt-only passwords and the SEC-11 unique indexes - is exercised end to end.
 * Skipped automatically when Docker is unavailable.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "platform.app.jwtSecret=test-only-jwt-secret-0123456789abcdef0123456789abcdef",
      "eureka.client.enabled=false",
      "spring.jpa.generate-ddl=false",
      "spring.jpa.hibernate.ddl-auto=validate"
    })
class UserServiceIntegrationTest {

  private static final MySQLContainer<?> MYSQL =
      new MySQLContainer<>("mysql:8.0")
          .withDatabaseName("user_service_it")
          .withUsername("root")
          .withPassword("root");

  static {
    // Start eagerly: DynamicPropertySource is resolved while the Spring
    // context bootstraps, before @Testcontainers' @BeforeAll would run.
    MYSQL.start();
  }

  @DynamicPropertySource
  static void datasourceProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
    registry.add("spring.datasource.username", MYSQL::getUsername);
    registry.add("spring.datasource.password", MYSQL::getPassword);
  }

  @Autowired private UserService userService;

  @Autowired private UserRepository userRepository;

  @Autowired private RoleRepository roleRepository;

  @Test
  void flywaySeedsTheRoles() {
    assertThat(roleRepository.findFirstByRole(RoleEnum.ROLE_USER)).isPresent();
    assertThat(roleRepository.findFirstByRole(RoleEnum.ROLE_ADMIN)).isPresent();
    assertThat(roleRepository.findFirstByRole(RoleEnum.ROLE_PM)).isPresent();
  }

  @Test
  void createUserPersistsWithServerGeneratedIdAndSeededRole() {
    User created =
        userService.createUser(new User("it-alice", "it-alice@example.com", bcryptHash()));

    assertThat(created.getUserId()).isNotBlank();
    assertThat(created.getRoles()).extracting("role").containsExactly(RoleEnum.ROLE_USER);
    assertThat(userRepository.findByUsername("it-alice")).isPresent();
  }

  @Test
  void duplicateUsernameIsAConflictFromTheUniqueIndex() {
    userService.createUser(new User("it-bob", "it-bob@example.com", bcryptHash()));

    ResponseStatusException exception =
        assertThrows(
            ResponseStatusException.class,
            () ->
                userService.createUser(
                    new User("it-bob", "it-bob-other@example.com", bcryptHash())));

    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
  }

  @Test
  void duplicateEmailIsAConflictFromTheUniqueIndex() {
    userService.createUser(new User("it-carol", "it-carol@example.com", bcryptHash()));

    ResponseStatusException exception =
        assertThrows(
            ResponseStatusException.class,
            () ->
                userService.createUser(
                    new User("it-carol-2", "it-carol@example.com", bcryptHash())));

    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
  }

  @Test
  void plaintextPasswordIsRejected() {
    assertThatThrownBy(
            () -> userService.createUser(new User("it-dave", "it-dave@example.com", "password123")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("BCrypt");
  }

  @Test
  void removeUserDeletesThePersistedRow() {
    User created = userService.createUser(new User("it-erin", "it-erin@example.com", bcryptHash()));

    userService.removeUser(created.getUserId());

    assertThat(userRepository.findById(created.getUserId())).isEmpty();
  }

  private static String bcryptHash() {
    // A well-formed BCrypt hash (cost 12); the service validates the shape, not the password.
    return "$2b$12$abcdefghijklmnopqrstuvABCDEFGHIJKLMNOPQRSTUVWXYZ01234";
  }
}
