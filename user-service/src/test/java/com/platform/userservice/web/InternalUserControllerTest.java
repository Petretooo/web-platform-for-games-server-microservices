package com.platform.userservice.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.userservice.dto.UserCredentialsDto;
import com.platform.userservice.dto.UserResponse;
import com.platform.userservice.model.Role;
import com.platform.userservice.model.User;
import com.platform.userservice.service.user.UserService;
import com.platform.userservice.util.RoleEnum;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;

/**
 * Unit tests for {@link InternalUserController}: credential lookups carry the password hash, a
 * missing user is a 404, and the internal list returns every user.
 */
@ExtendWith(MockitoExtension.class)
class InternalUserControllerTest {

  private static final String USERNAME = "smoketest";

  private static final String EMAIL = "smoketest@example.com";

  private static final String PASSWORD = "Passw0rd!";

  private static final String USER_ID = "userId";

  private static final int SINGLE_ELEMENT_COUNT = 1;

  @Mock private UserService userService;

  @InjectMocks private InternalUserController controller;

  @Test
  void testGetUserCredentialsByUsernameCarriesThePasswordHash() {

    User persistedUser = newUser();
    when(userService.findUserByUsername(USERNAME)).thenReturn(Optional.of(persistedUser));

    ResponseEntity<UserCredentialsDto> response = controller.getUserCredentialsByUsername(USERNAME);

    verify(userService).findUserByUsername(USERNAME);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody().username()).isEqualTo(USERNAME);
    assertThat(response.getBody().password()).isEqualTo(PASSWORD);
    assertThat(response.getBody().roles()).hasSize(SINGLE_ELEMENT_COUNT);
  }

  @Test
  void testGetUserCredentialsByUsernameThrowsNotFoundWhenMissing() {

    when(userService.findUserByUsername(USERNAME)).thenReturn(Optional.empty());

    org.springframework.web.server.ResponseStatusException exception =
        org.junit.jupiter.api.Assertions.assertThrows(
            org.springframework.web.server.ResponseStatusException.class,
            () -> controller.getUserCredentialsByUsername(USERNAME));

    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void testGetUserCredentialsByIdCarriesThePasswordHash() {

    User persistedUser = newUser();
    when(userService.findUserById(USER_ID)).thenReturn(Optional.of(persistedUser));

    ResponseEntity<UserCredentialsDto> response = controller.getUserCredentials(USER_ID);

    verify(userService).findUserById(USER_ID);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody().password()).isEqualTo(PASSWORD);
  }

  @Test
  void testGetUserCredentialsByIdThrowsNotFoundWhenMissing() {

    when(userService.findUserById(USER_ID)).thenReturn(Optional.empty());

    org.springframework.web.server.ResponseStatusException exception =
        org.junit.jupiter.api.Assertions.assertThrows(
            org.springframework.web.server.ResponseStatusException.class,
            () -> controller.getUserCredentials(USER_ID));

    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void testListAllUsersReturnsEveryUser() {

    when(userService.getAllUsers()).thenReturn(List.of(newUser()));

    ResponseEntity<List<UserResponse>> response = controller.listAllUsers();

    verify(userService).getAllUsers();
    HttpStatusCode responseStatus = response.getStatusCode();
    assertThat(responseStatus).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).hasSize(SINGLE_ELEMENT_COUNT);
  }

  private static User newUser() {

    User user = new User(USERNAME, EMAIL, PASSWORD);
    user.setUserId(USER_ID);
    user.setRoles(Set.of(new Role(RoleEnum.ROLE_USER)));
    return user;
  }
}
