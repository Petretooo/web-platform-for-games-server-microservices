package security.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import security.config.SessionSecurityContextRepository;
import security.dto.request.LoginForm;
import security.dto.request.SignUpForm;
import security.dto.response.JwtResponse;
import security.model.Role;
import security.model.User;
import security.service.jwt.JwtProvider;
import security.service.userdetails.UserPrinciple;
import security.util.RoleEnum;
import security.util.UserServiceException;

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

  @Mock private RestTemplate restTemplate;

  @Mock private PasswordEncoder encoder;

  @Mock private JwtProvider jwtProvider;

  @Mock private SessionSecurityContextRepository securityContextRepository;

  @InjectMocks private AuthServiceImpl authService;

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  private static UserPrinciple principal() {
    return new UserPrinciple(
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
    LoginForm loginRequest = new LoginForm();
    loginRequest.setUsername(USERNAME);
    loginRequest.setPassword(PASSWORD);
    return loginRequest;
  }

  private static SignUpForm signUpForm() {
    SignUpForm signUpRequest = new SignUpForm();
    signUpRequest.setUsername(USERNAME);
    signUpRequest.setEmail(EMAIL);
    signUpRequest.setPassword(PASSWORD);
    return signUpRequest;
  }

  @Test
  void testAuthenticateUserStoresTheContextAndIssuesTheJwtForTheUser() {

    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            principal(), PASSWORD, principal().getAuthorities());

    when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
        .thenReturn(authentication);
    when(jwtProvider.generateJwtToken(authentication)).thenReturn(JWT);
    when(restTemplate.getForObject(
            eq(AuthServiceImpl.INTERNAL_USER_URL), eq(User.class), eq(USERNAME)))
        .thenReturn(wireUser());

    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    JwtResponse jwtResponse = authService.authenticateUser(loginForm(), request, response);

    assertThat(jwtResponse.getAccessToken()).isEqualTo(JWT);
    assertThat(jwtResponse.getUserId()).isEqualTo(USER_ID);
    assertThat(jwtResponse.getUsername()).isEqualTo(USERNAME);
    assertThat(jwtResponse.getAuthorities().stream().map(GrantedAuthority::getAuthority))
        .containsExactly(ROLE_NAME);

    assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(authentication);
    verify(securityContextRepository).saveContext(any(), eq(request), eq(response));
  }

  @Test
  void testAuthenticateUserWrapsAFailingUserLookupInUserServiceException() {

    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            principal(), PASSWORD, principal().getAuthorities());

    when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
        .thenReturn(authentication);
    when(jwtProvider.generateJwtToken(authentication)).thenReturn(JWT);
    when(restTemplate.getForObject(anyString(), eq(User.class), ArgumentMatchers.<Object>any()))
        .thenThrow(new RestClientException(CONNECTION_FAILURE));

    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    assertThatThrownBy(() -> authService.authenticateUser(loginForm(), request, response))
        .isInstanceOf(UserServiceException.class)
        .hasMessageContaining(CONNECTION_FAILURE);
  }

  @Test
  void testRegisterUserCreatesTheUserWithTheEncodedPasswordAndTheDefaultRole() {

    when(restTemplate.getForObject(eq(AuthServiceImpl.USER_URL), eq(User.class), eq(USERNAME)))
        .thenReturn(null);
    when(encoder.encode(PASSWORD)).thenReturn(HASHED_PASSWORD);

    SignUpOutcome signUpOutcome = authService.registerUser(signUpForm());

    assertThat(signUpOutcome).isEqualTo(SignUpOutcome.SUCCESS);

    ArgumentCaptor<User> createdUser = ArgumentCaptor.forClass(User.class);
    verify(restTemplate)
        .postForObject(eq(AuthServiceImpl.USERS_URL), createdUser.capture(), eq(User.class));

    User newUser = createdUser.getValue();
    assertThat(newUser.getUsername()).isEqualTo(USERNAME);
    assertThat(newUser.getEmail()).isEqualTo(EMAIL);
    assertThat(newUser.getPassword()).isEqualTo(HASHED_PASSWORD);
    assertThat(newUser.getRoles()).extracting(Role::getRole).containsExactly(RoleEnum.ROLE_USER);
  }

  @Test
  void testRegisterUserRefusesATakenUsernameWithoutCreating() {

    when(restTemplate.getForObject(eq(AuthServiceImpl.USER_URL), eq(User.class), eq(USERNAME)))
        .thenReturn(wireUser());

    SignUpOutcome signUpOutcome = authService.registerUser(signUpForm());

    assertThat(signUpOutcome).isEqualTo(SignUpOutcome.USERNAME_TAKEN);
    verify(restTemplate, never()).postForObject(anyString(), any(), eq(User.class));
  }

  @Test
  void testRegisterUserWrAFailingExistenceCheckInUserServiceException() {

    when(restTemplate.getForObject(anyString(), eq(User.class), ArgumentMatchers.<Object>any()))
        .thenThrow(new RestClientException(CONNECTION_FAILURE));

    assertThatThrownBy(() -> authService.registerUser(signUpForm()))
        .isInstanceOf(UserServiceException.class)
        .hasMessageContaining(CONNECTION_FAILURE);
  }

  @Test
  void testRegisterUserWrAFailingCreationInUserServiceException() {

    when(restTemplate.getForObject(eq(AuthServiceImpl.USER_URL), eq(User.class), eq(USERNAME)))
        .thenReturn(null);
    when(encoder.encode(PASSWORD)).thenReturn(HASHED_PASSWORD);
    when(restTemplate.postForObject(anyString(), any(), eq(User.class)))
        .thenThrow(new RestClientException(CONNECTION_FAILURE));

    assertThatThrownBy(() -> authService.registerUser(signUpForm()))
        .isInstanceOf(UserServiceException.class)
        .hasMessageContaining(CONNECTION_FAILURE);
  }

  @Test
  void testGetCurrentUsernameReadsTheUserDetailsPrincipal() {

    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                principal(), null, principal().getAuthorities()));

    String username = authService.getCurrentUsername();

    assertThat(username).isEqualTo(USERNAME);
  }

  @Test
  void testGetCurrentUsernameYieldsNullForAPrincipalWithoutUserDetails() {

    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken("anonymousUser", null));

    String username = authService.getCurrentUsername();

    assertThat(username).isNull();
  }
}
