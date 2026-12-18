package security.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import security.dto.request.LoginForm;
import security.dto.request.SignUpForm;
import security.dto.response.JwtResponse;
import security.dto.response.ResponseMessage;
import security.model.Role;
import security.model.User;
import security.util.RoleEnum;

/**
 * Wire-contract tests: every model and DTO round-trips through real Jackson serialization so the
 * auth payloads keep their exact shape — the User creator keys, the JwtResponse access-token keys
 * and the single-key message response are contracts the clients read.
 */
class WireContractTest {

  private static final String USER_ID = "user-id-1";

  private static final String USERNAME = "petar";

  private static final String EMAIL = "petar@example.com";

  private static final String PASSWORD = "Passw0rd!";

  private static final String PASSWORD_HASH = "hashed-password";

  private static final String JWT = "platform.jwt.token";

  private static final String TOKEN_TYPE = "Bearer";

  private static final String ROLE_NAME = "ROLE_USER";

  private static final String MESSAGE = "User petar is registered successfully!";

  private static final String OTHER_TOKEN = "other.jwt.token";

  private static final String OTHER_TOKEN_TYPE = "Token";

  private static final String OTHER_USER_ID = "other-user-id";

  private static final String OTHER_USERNAME = "other-user";

  private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

  @Test
  void testUserDeserializesUnderItsCreatorKeys() throws Exception {

    String json =
        """
        {"userId":"user-id-1","username":"petar","email":"petar@example.com",
         "password":"hashed-password","roles":[{"role":"ROLE_USER"}],
         "userStats":null,"rank":null}
        """;

    User parsed = objectMapper.readValue(json, User.class);

    assertThat(parsed.getUserId()).isEqualTo(USER_ID);
    assertThat(parsed.getUsername()).isEqualTo(USERNAME);
    assertThat(parsed.getEmail()).isEqualTo(EMAIL);
    assertThat(parsed.getPassword()).isEqualTo(PASSWORD_HASH);
    assertThat(parsed.getRoles()).extracting(Role::getRole).containsExactly(RoleEnum.ROLE_USER);
    assertThat(parsed.getUserStats()).isNull();
    assertThat(parsed.getRank()).isNull();
  }

  @Test
  void testUserRoundTrips() throws Exception {

    User user = new User(USERNAME, EMAIL, PASSWORD_HASH);

    String json = objectMapper.writeValueAsString(user);
    User parsed = objectMapper.readValue(json, User.class);

    assertThat(parsed.getUsername()).isEqualTo(USERNAME);
    assertThat(parsed.getEmail()).isEqualTo(EMAIL);
    assertThat(parsed.getPassword()).isEqualTo(PASSWORD_HASH);
    assertThat(parsed.getRoles()).isEmpty();
  }

  @Test
  void testJwtResponseSerializesTheAccessTokenContract() throws Exception {

    JwtResponse jwtResponse =
        new JwtResponse(JWT, USER_ID, USERNAME, List.of(new SimpleGrantedAuthority(ROLE_NAME)));

    String json = objectMapper.writeValueAsString(jwtResponse);

    assertThat(json).contains("\"accessToken\":\"" + JWT + "\"");
    assertThat(json).contains("\"tokenType\":\"" + TOKEN_TYPE + "\"");
    assertThat(json).contains("\"userId\":\"" + USER_ID + "\"");
    assertThat(json).contains("\"username\":\"" + USERNAME + "\"");
    assertThat(json).contains("\"authorities\":[{\"authority\":\"" + ROLE_NAME + "\"}]");
    assertThat(json).doesNotContain("\"token\":");
  }

  @Test
  void testJwtResponseSettersOverrideTheIssuedValues() {

    JwtResponse jwtResponse =
        new JwtResponse(JWT, USER_ID, USERNAME, List.of(new SimpleGrantedAuthority(ROLE_NAME)));

    jwtResponse.setAccessToken(OTHER_TOKEN);
    jwtResponse.setTokenType(OTHER_TOKEN_TYPE);
    jwtResponse.setUserId(OTHER_USER_ID);
    jwtResponse.setUsername(OTHER_USERNAME);

    assertThat(jwtResponse.getAccessToken()).isEqualTo(OTHER_TOKEN);
    assertThat(jwtResponse.getTokenType()).isEqualTo(OTHER_TOKEN_TYPE);
    assertThat(jwtResponse.getUserId()).isEqualTo(OTHER_USER_ID);
    assertThat(jwtResponse.getUsername()).isEqualTo(OTHER_USERNAME);
  }

  @Test
  void testResponseMessageCarriesTheSingleMessageKey() throws Exception {

    String json = objectMapper.writeValueAsString(new ResponseMessage(MESSAGE));

    assertThat(json).isEqualTo("{\"message\":\"" + MESSAGE + "\"}");
  }

  @Test
  void testLoginFormRoundTrips() throws Exception {

    LoginForm loginForm = new LoginForm();
    loginForm.setUsername(USERNAME);
    loginForm.setPassword(PASSWORD);

    String json = objectMapper.writeValueAsString(loginForm);
    LoginForm parsed = objectMapper.readValue(json, LoginForm.class);

    assertThat(parsed.getUsername()).isEqualTo(USERNAME);
    assertThat(parsed.getPassword()).isEqualTo(PASSWORD);
  }

  @Test
  void testSignUpFormRoundTrips() throws Exception {

    SignUpForm signUpForm = new SignUpForm();
    signUpForm.setUsername(USERNAME);
    signUpForm.setEmail(EMAIL);
    signUpForm.setPassword(PASSWORD);
    signUpForm.setRole(Set.of(ROLE_NAME));

    String json = objectMapper.writeValueAsString(signUpForm);
    SignUpForm parsed = objectMapper.readValue(json, SignUpForm.class);

    assertThat(parsed.getUsername()).isEqualTo(USERNAME);
    assertThat(parsed.getEmail()).isEqualTo(EMAIL);
    assertThat(parsed.getPassword()).isEqualTo(PASSWORD);
    assertThat(parsed.getRole()).containsExactly(ROLE_NAME);
  }

  @Test
  void testRoleRoundTripsWithItsEnum() throws Exception {

    String json = objectMapper.writeValueAsString(new Role(RoleEnum.ROLE_PM));
    Role parsed = objectMapper.readValue(json, Role.class);

    assertThat(parsed.getRole()).isEqualTo(RoleEnum.ROLE_PM);
  }
}
