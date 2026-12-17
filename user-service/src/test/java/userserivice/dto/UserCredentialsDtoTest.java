package userserivice.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;
import userserivice.model.Role;
import userserivice.model.User;
import userserivice.util.RoleEnum;

/**
 * Unit tests for {@link UserCredentialsDto}: the internal mapping must carry every field of the
 * account — including the password hash security-service authenticates against.
 */
class UserCredentialsDtoTest {

  private static final String USERNAME = "smoketest";

  private static final String EMAIL = "smoketest@example.com";

  private static final String PASSWORD = "Passw0rd!";

  private static final String USER_ID = "userId";

  private static final RoleEnum DEFAULT_ROLE = RoleEnum.ROLE_USER;

  @Test
  void testFromMapsEveryFieldOfTheUser() {

    User persistedUser = new User(USERNAME, EMAIL, PASSWORD);
    persistedUser.setUserId(USER_ID);
    Set<Role> defaultRoles = Set.of(new Role(DEFAULT_ROLE));
    persistedUser.setRoles(defaultRoles);

    UserCredentialsDto credentials = UserCredentialsDto.from(persistedUser);

    String credentialsUserId = credentials.getUserId();
    assertThat(credentialsUserId).isEqualTo(USER_ID);

    String credentialsUsername = credentials.getUsername();
    assertThat(credentialsUsername).isEqualTo(USERNAME);

    String credentialsEmail = credentials.getEmail();
    assertThat(credentialsEmail).isEqualTo(EMAIL);

    String credentialsPassword = credentials.getPassword();
    assertThat(credentialsPassword).isEqualTo(PASSWORD);

    Set<Role> credentialsRoles = credentials.getRoles();
    assertThat(credentialsRoles).isSameAs(defaultRoles);
  }
}
