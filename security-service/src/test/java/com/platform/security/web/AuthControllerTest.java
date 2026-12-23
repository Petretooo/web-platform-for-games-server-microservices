package com.platform.security.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.security.dto.request.LoginForm;
import com.platform.security.dto.request.SignUpForm;
import com.platform.security.dto.response.CurrentUserResponse;
import com.platform.security.dto.response.JwtResponse;
import com.platform.security.dto.response.ResponseMessage;
import com.platform.security.service.AuthRateLimiter;
import com.platform.security.service.AuthService;
import com.platform.security.service.SignUpOutcome;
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
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;

/**
 * Unit tests for {@link AuthController}: every endpoint delegates to the authentication service and maps
 * its result to the historical response contract — sign-in is a 200 with the JWT response, sign-up
 * is a 200 on success and a 400 on a taken username, and the context endpoint is a 200 with the
 * username or an empty body.
 */
@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

  private static final String USERNAME = "petar";

  private static final String PASSWORD = "Passw0rd!";

  private static final String USER_ID = "user-id-1";

  private static final String JWT = "platform.jwt.token";

  private static final String REGISTERED_MESSAGE = "User petar is registered successfully!";

  private static final String USERNAME_TAKEN_MESSAGE = "Fail -> Username is already taken!";

  @Mock private AuthService authService;

  @Mock private AuthRateLimiter rateLimiter;

  @InjectMocks private AuthController authController;

  @Test
  void testAuthenticateUserReturnsTheJwtResponseFromTheService() {

    LoginForm loginRequest = new LoginForm(USERNAME, PASSWORD);

    JwtResponse jwtResponse =
        new JwtResponse(JWT, USER_ID, USERNAME, List.of(new SimpleGrantedAuthority("ROLE_USER")));

    when(rateLimiter.tryLogin(anyString())).thenReturn(true);
    when(authService.authenticateUser(loginRequest)).thenReturn(jwtResponse);

    ResponseEntity<JwtResponse> entity =
        authController.issueToken(loginRequest, new MockHttpServletRequest());

    verify(authService).authenticateUser(loginRequest);
    assertThat(entity.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(entity.getBody()).isSameAs(jwtResponse);
  }

  @Test
  void testRegisterUserReturnsTheSuccessMessageOnSignUpOutcomeSuccess() {

    SignUpForm signUpForm = new SignUpForm(USERNAME, "petar@example.com", Set.of(), PASSWORD);

    when(rateLimiter.trySignup(anyString())).thenReturn(true);
    when(authService.registerUser(signUpForm)).thenReturn(SignUpOutcome.SUCCESS);

    ResponseEntity<ResponseMessage> entity =
        authController.registerUser(signUpForm, new MockHttpServletRequest());

    verify(authService).registerUser(signUpForm);
    assertThat(entity.getStatusCode()).isEqualTo(HttpStatus.OK);

    ResponseMessage responseBody = entity.getBody();
    assertThat(responseBody).isNotNull();
    assertThat(responseBody.message()).isEqualTo(REGISTERED_MESSAGE);
  }

  @Test
  void testRegisterUserThrowsConflictOnSignUpOutcomeUsernameTaken() {

    SignUpForm signUpForm = new SignUpForm(USERNAME, "petar@example.com", Set.of(), PASSWORD);

    when(rateLimiter.trySignup(anyString())).thenReturn(true);
    when(authService.registerUser(signUpForm)).thenReturn(SignUpOutcome.USERNAME_TAKEN);

    ResponseStatusException exception =
        assertThrows(
            ResponseStatusException.class,
            () -> authController.registerUser(signUpForm, new MockHttpServletRequest()));

    verify(authService).registerUser(signUpForm);
    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(exception.getReason()).isEqualTo(USERNAME_TAKEN_MESSAGE);
  }

  @Test
  void testGetCurrentUserReturnsTheCurrentUserFromTheService() {

    CurrentUserResponse currentUser =
        new CurrentUserResponse(USER_ID, USERNAME, List.of("ROLE_USER"));
    when(authService.getCurrentUser()).thenReturn(currentUser);

    ResponseEntity<CurrentUserResponse> entity = authController.getCurrentUser();

    verify(authService).getCurrentUser();
    assertThat(entity.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(entity.getBody()).isSameAs(currentUser);
  }

  @Test
  void testGetCurrentUserThrowsUnauthorizedWhenTheServiceFindsNoUser() {

    when(authService.getCurrentUser()).thenReturn(null);

    ResponseStatusException exception =
        assertThrows(ResponseStatusException.class, () -> authController.getCurrentUser());

    verify(authService).getCurrentUser();
    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
  }
}
