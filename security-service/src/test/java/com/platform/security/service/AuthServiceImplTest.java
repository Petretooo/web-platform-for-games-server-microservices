package com.platform.security.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.security.client.UserServiceClient;
import com.platform.security.dto.request.LoginForm;
import com.platform.security.dto.request.SignUpForm;
import com.platform.security.dto.response.CurrentUserResponse;
import com.platform.security.dto.response.JwtResponse;
import com.platform.security.model.Role;
import com.platform.security.model.User;
import com.platform.security.service.jwt.JwtProvider;
import com.platform.security.service.userdetails.UserPrincipal;
import com.platform.security.util.RoleEnum;
import com.platform.security.util.UserServiceException;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.client.RestClientException;

/**
 * Unit tests for {@link AuthServiceImpl}: sign-in authenticates the form, stores the security
 * context in the session and issues the JWT for the user behind the internal endpoint; sign-up
 * creates the user only when the username is free; the context endpoint reads the username from
 * the security context and yields null for a principal without user details.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

  private static final String USERNAME = "petar";

  private static final String EMAIL = "petar@example.com";

  private static final String PASSWORD = "Passw0rd!";

  private static final String HASHED_PASSWORD = "hashed-password";

  private static final String USER_ID = "user-id-1";

  private static final String JWT = "platform.jwt.token";

  private static final String ROLE_NAME = "ROLE_USER";

  private static final String CONNECTION_FAILURE = "connection refused";

  @Mock private AuthenticationManager authenticationManager;

  @Mock private UserServiceClient userServiceClient;

  @Mock private PasswordEncoder encoder;

  @Mock private JwtProvider jwtProvider;

  @InjectMocks private AuthServiceImpl authService;

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  private static UserPrincipal principal() {
    return new UserPrincipal(
        USER_ID, USERNAME, EMAIL, HASHED_PASSWORD, List.of(new SimpleGrantedAuthority(ROLE_NAME)));
  }

  private static User wireUser() {
    return new User(
        USER_ID,
        USERNAME,
        EMAIL,
        HASHED_PASSWORD,
        Set.of(new Role(RoleEnum.ROLE_USER)),
        null,
        null);
  }

  private static LoginForm loginForm() {
    return new LoginForm(USERNAME, PASSWORD);
  }

  private static SignUpForm signUpForm() {
    return new SignUpForm(USERNAME, EMAIL, Set.of(), PASSWORD);
  }

  @Test
  void testAuthenticateUserStoresTheContextAndIssuesTheJwtForTheUser() {

    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            principal(), PASSWORD, principal().getAuthorities());

    when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
        .thenReturn(authentication);
    when(jwtProvider.generateJwtToken(authentication)).thenReturn(JWT);
    when(userServiceClient.findInternalByUsername(USERNAME)).thenReturn(wireUser());

    JwtResponse jwtResponse = authService.authenticateUser(loginForm());

    assertThat(jwtResponse.accessToken()).isEqualTo(JWT);
    assertThat(jwtResponse.userId()).isEqualTo(USER_ID);
    assertThat(jwtResponse.username()).isEqualTo(USERNAME);
    assertThat(jwtResponse.authorities().stream().map(GrantedAuthority::getAuthority))
        .containsExactly(ROLE_NAME);

    assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(authentication);
  }

  @Test
  void testAuthenticateUserWithWrongPasswordIssuesNoJwtAndSetsNoContext() {

    when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
        .thenThrow(
            new org.springframework.security.authentication.BadCredentialsException(
                "Bad credentials"));

    assertThatThrownBy(() -> authService.authenticateUser(loginForm()))
        .isInstanceOf(org.springframework.security.authentication.BadCredentialsException.class);

    // Failed auth must not issue a token, look the user up, or bind a principal.
    verify(jwtProvider, never()).generateJwtToken(any());
    verify(userServiceClient, never()).findInternalByUsername(anyString());
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
  }

  @Test
  void testAuthenticateUserWrapsAFailingUserLookupInUserServiceException() {

    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            principal(), PASSWORD, principal().getAuthorities());

    when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
        .thenReturn(authentication);
    when(jwtProvider.generateJwtToken(authentication)).thenReturn(JWT);
    when(userServiceClient.findInternalByUsername(anyString()))
        .thenThrow(new RestClientException(CONNECTION_FAILURE));

    assertThatThrownBy(() -> authService.authenticateUser(loginForm()))
        .isInstanceOf(UserServiceException.class)
        .hasMessageContaining(CONNECTION_FAILURE);
  }

  @Test
  void testRegisterUserCreatesTheUserWithTheEncodedPasswordAndTheDefaultRole() {

    when(userServiceClient.findByUsername(USERNAME)).thenReturn(null);
    when(encoder.encode(PASSWORD)).thenReturn(HASHED_PASSWORD);

    SignUpOutcome signUpOutcome = authService.registerUser(signUpForm());

    assertThat(signUpOutcome).isEqualTo(SignUpOutcome.SUCCESS);

    ArgumentCaptor<User> createdUser = ArgumentCaptor.forClass(User.class);
    verify(userServiceClient).createUser(createdUser.capture());

    User newUser = createdUser.getValue();
    assertThat(newUser.getUsername()).isEqualTo(USERNAME);
    assertThat(newUser.getEmail()).isEqualTo(EMAIL);
    assertThat(newUser.getPassword()).isEqualTo(HASHED_PASSWORD);
    assertThat(newUser.getRoles()).extracting(Role::getRole).containsExactly(RoleEnum.ROLE_USER);
  }

  @Test
  void testRegisterUserNormalizesUsernameAndEmail() {

    when(userServiceClient.findByUsername(USERNAME)).thenReturn(null);
    when(encoder.encode(PASSWORD)).thenReturn(HASHED_PASSWORD);

    SignUpOutcome signUpOutcome =
        authService.registerUser(
            new SignUpForm(
                "  " + USERNAME + " ", "  " + EMAIL.toUpperCase() + " ", Set.of(), PASSWORD));

    assertThat(signUpOutcome).isEqualTo(SignUpOutcome.SUCCESS);

    ArgumentCaptor<User> createdUser = ArgumentCaptor.forClass(User.class);
    verify(userServiceClient).createUser(createdUser.capture());
    assertThat(createdUser.getValue().getUsername()).isEqualTo(USERNAME);
    assertThat(createdUser.getValue().getEmail()).isEqualTo(EMAIL);
  }

  @Test
  void testRegisterUserRefusesATakenUsernameWithoutCreating() {

    when(userServiceClient.findByUsername(USERNAME)).thenReturn(wireUser());

    SignUpOutcome signUpOutcome = authService.registerUser(signUpForm());

    assertThat(signUpOutcome).isEqualTo(SignUpOutcome.USERNAME_TAKEN);
    verify(userServiceClient, never()).createUser(any(User.class));
  }

  @Test
  void testRegisterUserWrAFailingExistenceCheckInUserServiceException() {

    when(userServiceClient.findByUsername(anyString()))
        .thenThrow(new RestClientException(CONNECTION_FAILURE));

    assertThatThrownBy(() -> authService.registerUser(signUpForm()))
        .isInstanceOf(UserServiceException.class)
        .hasMessageContaining(CONNECTION_FAILURE);
  }

  @Test
  void testRegisterUserWrAFailingCreationInUserServiceException() {

    when(userServiceClient.findByUsername(USERNAME)).thenReturn(null);
    when(encoder.encode(PASSWORD)).thenReturn(HASHED_PASSWORD);
    when(userServiceClient.createUser(any(User.class)))
        .thenThrow(new RestClientException(CONNECTION_FAILURE));

    assertThatThrownBy(() -> authService.registerUser(signUpForm()))
        .isInstanceOf(UserServiceException.class)
        .hasMessageContaining(CONNECTION_FAILURE);
  }

  @Test
  void testGetCurrentUserReadsTheUserDetailsPrincipal() {

    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                principal(), null, principal().getAuthorities()));

    CurrentUserResponse currentUser = authService.getCurrentUser();

    assertThat(currentUser.userId()).isEqualTo(USER_ID);
    assertThat(currentUser.username()).isEqualTo(USERNAME);
    assertThat(currentUser.authorities()).containsExactly(ROLE_NAME);
  }

  @Test
  void testGetCurrentUserYieldsNullForAPrincipalWithoutUserDetails() {

    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken("anonymousUser", null));

    assertThat(authService.getCurrentUser()).isNull();
  }
}
