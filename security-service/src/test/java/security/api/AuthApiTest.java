package security.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;
import security.dto.request.LoginForm;
import security.dto.request.SignUpForm;
import security.dto.response.JwtResponse;
import security.dto.response.ResponseMessage;
import security.service.AuthService;
import security.service.SignUpOutcome;

/**
 * Unit tests for {@link AuthApi}: every endpoint delegates to the authentication service and maps
 * its result to the historical response contract — sign-in is a 200 with the JWT response, sign-up
 * is a 200 on success and a 400 on a taken username, and the context endpoint is a 200 with the
 * username or an empty body.
 */
@ExtendWith(MockitoExtension.class)
class AuthApiTest {

  private static final String USERNAME = "petar";

  private static final String PASSWORD = "Passw0rd!";

  private static final String USER_ID = "user-id-1";

  private static final String JWT = "platform.jwt.token";

  private static final String REGISTERED_MESSAGE = "User petar is registered successfully!";

  private static final String USERNAME_TAKEN_MESSAGE = "Fail -> Username is already taken!";

  @Mock private AuthService authService;

  @InjectMocks private AuthApi authApi;

  @Test
  void testAuthenticateUserReturnsTheJwtResponseFromTheService() {

    LoginForm loginRequest = new LoginForm(USERNAME, PASSWORD);

    JwtResponse jwtResponse =
        new JwtResponse(JWT, USER_ID, USERNAME, List.of(new SimpleGrantedAuthority("ROLE_USER")));

    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    when(authService.authenticateUser(loginRequest, request, response)).thenReturn(jwtResponse);

    ResponseEntity<JwtResponse> entity = authApi.authenticateUser(loginRequest, request, response);

    verify(authService).authenticateUser(loginRequest, request, response);
    assertThat(entity.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(entity.getBody()).isSameAs(jwtResponse);
  }

  @Test
  void testRegisterUserReturnsTheSuccessMessageOnSignUpOutcomeSuccess() {

    SignUpForm signUpForm = new SignUpForm(USERNAME, "petar@example.com", Set.of(), PASSWORD);

    when(authService.registerUser(signUpForm)).thenReturn(SignUpOutcome.SUCCESS);

    ResponseEntity<ResponseMessage> entity = authApi.registerUser(signUpForm);

    verify(authService).registerUser(signUpForm);
    assertThat(entity.getStatusCode()).isEqualTo(HttpStatus.OK);

    ResponseMessage responseBody = entity.getBody();
    assertThat(responseBody).isNotNull();
    assertThat(responseBody.message()).isEqualTo(REGISTERED_MESSAGE);
  }

  @Test
  void testRegisterUserThrowsConflictOnSignUpOutcomeUsernameTaken() {

    SignUpForm signUpForm = new SignUpForm(USERNAME, "petar@example.com", Set.of(), PASSWORD);

    when(authService.registerUser(signUpForm)).thenReturn(SignUpOutcome.USERNAME_TAKEN);

    ResponseStatusException exception =
        assertThrows(ResponseStatusException.class, () -> authApi.registerUser(signUpForm));

    verify(authService).registerUser(signUpForm);
    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(exception.getReason()).isEqualTo(USERNAME_TAKEN_MESSAGE);
  }

  @Test
  void testGetContextUserReturnsTheUsernameFromTheService() {

    when(authService.getCurrentUsername()).thenReturn(USERNAME);

    ResponseEntity<String> entity =
        authApi.getContextUser(new MockHttpServletRequest(), new MockHttpServletResponse());

    verify(authService).getCurrentUsername();
    assertThat(entity.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(entity.getBody()).isEqualTo(USERNAME);
  }

  @Test
  void testGetContextUserReturnsAnEmptyBodyWhenTheServiceFindsNoUsername() {

    when(authService.getCurrentUsername()).thenReturn(null);

    ResponseEntity<String> entity =
        authApi.getContextUser(new MockHttpServletRequest(), new MockHttpServletResponse());

    verify(authService).getCurrentUsername();
    assertThat(entity.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(entity.getBody()).isNull();
  }
}
