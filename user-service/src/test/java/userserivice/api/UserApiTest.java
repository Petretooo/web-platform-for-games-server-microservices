package userserivice.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import userserivice.dto.CreateUserCommand;
import userserivice.dto.UserCredentialsDto;
import userserivice.dto.UserResponse;
import userserivice.model.Role;
import userserivice.model.User;
import userserivice.service.user.UserService;
import userserivice.util.RoleEnum;

/**
 * Unit tests for {@link UserApi}: every endpoint delegates to the user service and maps the result
 * to the historical response contract — a found user is a 200 with a body, a missing user is a 200
 * with an empty body, creation is a 201 with the collection Location and deletion is a 204.
 */
@ExtendWith(MockitoExtension.class)
class UserApiTest {

  private static final String USERNAME = "smoketest";

  private static final String EMAIL = "smoketest@example.com";

  private static final String PASSWORD = "Passw0rd!";

  private static final String USER_ID = "userId";

  private static final int SINGLE_ELEMENT_COUNT = 1;

  @Mock private UserService userService;

  @InjectMocks private UserApi userApi;

  @Test
  void testGetUserReturnsTheUserWhenFound() {

    User persistedUser = newUser();
    Optional<User> foundUser = Optional.of(persistedUser);
    when(userService.findUserByName(USERNAME)).thenReturn(foundUser);

    ResponseEntity<UserResponse> response = userApi.getUser(USERNAME);

    verify(userService).findUserByName(USERNAME);
    HttpStatusCode responseStatus = response.getStatusCode();
    assertThat(responseStatus).isEqualTo(HttpStatus.OK);

    UserResponse responseBody = response.getBody();
    assertThat(responseBody.userId()).isEqualTo(USER_ID);
    assertThat(responseBody.username()).isEqualTo(USERNAME);
    assertThat(responseBody.email()).isEqualTo(EMAIL);
  }

  @Test
  void testGetUserThrowsNotFoundWhenMissing() {

    Optional<User> noUser = Optional.empty();
    when(userService.findUserByName(USERNAME)).thenReturn(noUser);

    org.springframework.web.server.ResponseStatusException exception =
        org.junit.jupiter.api.Assertions.assertThrows(
            org.springframework.web.server.ResponseStatusException.class,
            () -> userApi.getUser(USERNAME));

    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void testGetUserByIdReturnsTheUserWhenFound() {

    User persistedUser = newUser();
    Optional<User> foundUser = Optional.of(persistedUser);
    when(userService.findUserById(USER_ID)).thenReturn(foundUser);

    ResponseEntity<UserResponse> response = userApi.getUserById(USER_ID);

    verify(userService).findUserById(USER_ID);
    HttpStatusCode responseStatus = response.getStatusCode();
    assertThat(responseStatus).isEqualTo(HttpStatus.OK);

    UserResponse responseBody = response.getBody();
    assertThat(responseBody.userId()).isEqualTo(USER_ID);
    assertThat(responseBody.username()).isEqualTo(USERNAME);
  }

  @Test
  void testGetUserByIdThrowsNotFoundWhenMissing() {

    Optional<User> noUser = Optional.empty();
    when(userService.findUserById(USER_ID)).thenReturn(noUser);

    org.springframework.web.server.ResponseStatusException exception =
        org.junit.jupiter.api.Assertions.assertThrows(
            org.springframework.web.server.ResponseStatusException.class,
            () -> userApi.getUserById(USER_ID));

    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void testGetUserCredentialsCarriesThePasswordHash() {

    User persistedUser = newUser();
    Optional<User> foundUser = Optional.of(persistedUser);
    when(userService.findUserByName(USERNAME)).thenReturn(foundUser);

    ResponseEntity<UserCredentialsDto> response = userApi.getUserCredentials(USERNAME);

    verify(userService).findUserByName(USERNAME);
    HttpStatusCode responseStatus = response.getStatusCode();
    assertThat(responseStatus).isEqualTo(HttpStatus.OK);

    UserCredentialsDto credentials = response.getBody();
    String credentialsUsername = credentials.username();
    assertThat(credentialsUsername).isEqualTo(USERNAME);

    String credentialsPassword = credentials.password();
    assertThat(credentialsPassword).isEqualTo(PASSWORD);

    Set<Role> credentialsRoles = credentials.roles();
    int roleCount = credentialsRoles.size();
    assertThat(roleCount).isEqualTo(SINGLE_ELEMENT_COUNT);
  }

  @Test
  void testGetUserCredentialsThrowsNotFoundWhenMissing() {

    Optional<User> noUser = Optional.empty();
    when(userService.findUserByName(USERNAME)).thenReturn(noUser);

    org.springframework.web.server.ResponseStatusException exception =
        org.junit.jupiter.api.Assertions.assertThrows(
            org.springframework.web.server.ResponseStatusException.class,
            () -> userApi.getUserCredentials(USERNAME));

    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void testGetUserCredentialsByIdCarriesThePasswordHash() {

    User persistedUser = newUser();
    Optional<User> foundUser = Optional.of(persistedUser);
    when(userService.findUserById(USER_ID)).thenReturn(foundUser);

    ResponseEntity<UserCredentialsDto> response = userApi.getUserCredentialsById(USER_ID);

    verify(userService).findUserById(USER_ID);
    HttpStatusCode responseStatus = response.getStatusCode();
    assertThat(responseStatus).isEqualTo(HttpStatus.OK);

    UserCredentialsDto credentials = response.getBody();
    String credentialsPassword = credentials.password();
    assertThat(credentialsPassword).isEqualTo(PASSWORD);
  }

  @Test
  void testGetUserCredentialsByIdThrowsNotFoundWhenMissing() {

    Optional<User> noUser = Optional.empty();
    when(userService.findUserById(USER_ID)).thenReturn(noUser);

    org.springframework.web.server.ResponseStatusException exception =
        org.junit.jupiter.api.Assertions.assertThrows(
            org.springframework.web.server.ResponseStatusException.class,
            () -> userApi.getUserCredentialsById(USER_ID));

    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void testGetAllReturnsEveryUser() {

    User persistedUser = newUser();
    List<User> persistedUsers = List.of(persistedUser);
    when(userService.getAllUsers()).thenReturn(persistedUsers);

    ResponseEntity<List<UserResponse>> response = userApi.getAll(1, 20);

    verify(userService).getAllUsers();
    HttpStatusCode responseStatus = response.getStatusCode();
    assertThat(responseStatus).isEqualTo(HttpStatus.OK);

    List<UserResponse> responseBody = response.getBody();
    int userCount = responseBody.size();
    assertThat(userCount).isEqualTo(SINGLE_ELEMENT_COUNT);
  }

  @Test
  void testCreateUserRespondsCreatedWithTheResourceLocation() {

    CreateUserCommand command = new CreateUserCommand(USERNAME, EMAIL, PASSWORD);
    User createdUser = newUser();
    when(userService.createUser(org.mockito.ArgumentMatchers.any(User.class)))
        .thenReturn(createdUser);

    ResponseEntity<UserResponse> response = userApi.createUser(command);

    org.mockito.ArgumentCaptor<User> captor = org.mockito.ArgumentCaptor.forClass(User.class);
    verify(userService).createUser(captor.capture());
    assertThat(captor.getValue().getUsername()).isEqualTo(USERNAME);
    assertThat(captor.getValue().getEmail()).isEqualTo(EMAIL);
    assertThat(captor.getValue().getPassword()).isEqualTo(PASSWORD);
    assertThat(captor.getValue().getUserId()).isNull();
    HttpStatusCode responseStatus = response.getStatusCode();
    assertThat(responseStatus).isEqualTo(HttpStatus.CREATED);

    String basePath = UserApi.USERS_BASE_PATH;
    URI expectedLocation = URI.create(basePath + "/" + USER_ID);
    URI actualLocation = response.getHeaders().getLocation();
    assertThat(actualLocation).isEqualTo(expectedLocation);

    UserResponse responseBody = response.getBody();
    assertThat(responseBody.userId()).isEqualTo(USER_ID);
    assertThat(responseBody.username()).isEqualTo(USERNAME);
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void testDeleteUserRespondsNoContent() {

    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken(USERNAME, null, List.of()));
    ResponseEntity<Void> response = userApi.deleteUser(USER_ID);

    verify(userService).remove(USER_ID);
    HttpStatusCode responseStatus = response.getStatusCode();
    assertThat(responseStatus).isEqualTo(HttpStatus.NO_CONTENT);
    assertThat(response.getBody()).isNull();
  }

  @Test
  void testDeleteUserRequiresAuthentication() {

    org.junit.jupiter.api.Assertions.assertThrows(
        org.springframework.web.server.ResponseStatusException.class,
        () -> userApi.deleteUser(USER_ID));
    verify(userService, org.mockito.Mockito.never()).remove(USER_ID);
  }

  private static User newUser() {
    User user = new User(USERNAME, EMAIL, PASSWORD);
    user.setUserId(USER_ID);
    Set<Role> defaultRoles = Set.of(new Role(RoleEnum.ROLE_USER));
    user.setRoles(defaultRoles);
    return user;
  }
}
