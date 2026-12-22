package com.platform.userservice.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.userservice.dto.CreateUserCommand;
import com.platform.userservice.dto.UserResponse;
import com.platform.userservice.model.Role;
import com.platform.userservice.model.User;
import com.platform.userservice.service.user.UserService;
import com.platform.userservice.util.RoleEnum;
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

/**
 * Unit tests for {@link UserController}: every endpoint delegates to the user service and maps the
 * result to the response contract — a found user is a 200 with a body, a missing user is a 404,
 * creation is a 201 with the resource Location and deletion is a 204.
 */
@ExtendWith(MockitoExtension.class)
class UserControllerTest {

  private static final String USERNAME = "smoketest";

  private static final String EMAIL = "smoketest@example.com";

  private static final String PASSWORD = "Passw0rd!";

  private static final String USER_ID = "userId";

  private static final int SINGLE_ELEMENT_COUNT = 1;

  @Mock private UserService userService;

  @InjectMocks private UserController userController;

  @Test
  void testGetUserReturnsTheUserWhenFound() {

    User persistedUser = newUser();
    Optional<User> foundUser = Optional.of(persistedUser);
    when(userService.findUserByUsername(USERNAME)).thenReturn(foundUser);

    ResponseEntity<UserResponse> response = userController.getUserByUsername(USERNAME);

    verify(userService).findUserByUsername(USERNAME);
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
    when(userService.findUserByUsername(USERNAME)).thenReturn(noUser);

    org.springframework.web.server.ResponseStatusException exception =
        org.junit.jupiter.api.Assertions.assertThrows(
            org.springframework.web.server.ResponseStatusException.class,
            () -> userController.getUserByUsername(USERNAME));

    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void testGetUserByIdReturnsTheUserWhenFound() {

    User persistedUser = newUser();
    Optional<User> foundUser = Optional.of(persistedUser);
    when(userService.findUserById(USER_ID)).thenReturn(foundUser);

    ResponseEntity<UserResponse> response = userController.getUser(USER_ID);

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
            () -> userController.getUser(USER_ID));

    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void testGetAllReturnsEveryUser() {

    User persistedUser = newUser();
    List<User> persistedUsers = List.of(persistedUser);
    when(userService.getAllUsers()).thenReturn(persistedUsers);

    ResponseEntity<List<UserResponse>> response = userController.listUsers(1, 20);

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

    ResponseEntity<UserResponse> response = userController.createUser(command);

    org.mockito.ArgumentCaptor<User> captor = org.mockito.ArgumentCaptor.forClass(User.class);
    verify(userService).createUser(captor.capture());
    assertThat(captor.getValue().getUsername()).isEqualTo(USERNAME);
    assertThat(captor.getValue().getEmail()).isEqualTo(EMAIL);
    assertThat(captor.getValue().getPassword()).isEqualTo(PASSWORD);
    assertThat(captor.getValue().getUserId()).isNull();
    HttpStatusCode responseStatus = response.getStatusCode();
    assertThat(responseStatus).isEqualTo(HttpStatus.CREATED);

    String basePath = UserController.USERS_BASE_PATH;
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
    ResponseEntity<Void> response = userController.deleteUser(USER_ID);

    verify(userService).removeUser(USER_ID);
    HttpStatusCode responseStatus = response.getStatusCode();
    assertThat(responseStatus).isEqualTo(HttpStatus.NO_CONTENT);
    assertThat(response.getBody()).isNull();
  }

  @Test
  void testDeleteUserRequiresAuthentication() {

    org.junit.jupiter.api.Assertions.assertThrows(
        org.springframework.web.server.ResponseStatusException.class,
        () -> userController.deleteUser(USER_ID));
    verify(userService, org.mockito.Mockito.never()).removeUser(USER_ID);
  }

  private static User newUser() {
    User user = new User(USERNAME, EMAIL, PASSWORD);
    user.setUserId(USER_ID);
    Set<Role> defaultRoles = Set.of(new Role(RoleEnum.ROLE_USER));
    user.setRoles(defaultRoles);
    return user;
  }
}
