package com.platform.userservice.web;

import com.platform.common.api.PageSlice;
import com.platform.userservice.dto.CreateUserCommand;
import com.platform.userservice.dto.UserResponse;
import com.platform.userservice.model.User;
import com.platform.userservice.service.user.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * REST surface of the user service: the {@code /api/v1/users} collection. Users are addressed by
 * their server-generated id; lookup by username lives on the {@code by-username} sub-resource.
 * The endpoints stay thin — they parse and validate the request (API-01: command/response DTOs,
 * never the persistence entity on the wire), delegate to the user service and map the result to a
 * response; a missing user is a 404 (API-03).
 */
@Validated
@RestController
@RequestMapping(UserController.USERS_BASE_PATH)
@Tag(name = "Users", description = "User accounts and profiles")
public class UserController {

  /**
   * Base path of the user collection; also the Location of a created user.
   */
  static final String USERS_BASE_PATH = "/api/v1/users";

  /**
   * User service performing the account operations.
   */
  private final UserService userService;

  /**
   * Constructs the user controller over the user service.
   *
   * @param userService the service performing the account operations
   */
  public UserController(UserService userService) {
    this.userService = userService;
  }

  /**
   * Returns one bounded page of users ({@code page} is 1-based, {@code size} is capped at
   * {@link PageSlice#MAX_SIZE}).
   *
   * @param page the 1-based page number
   * @param size the page size
   * @return the users of the requested page
   */
  @Operation(
      summary =
          "Returns one bounded page of users ({@code page} is 1-based, {@code size} is capped at")
  @PreAuthorize("hasRole('ADMIN')")
  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<UserResponse>> listUsers(
      @RequestParam(defaultValue = "1") @Min(1) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(PageSlice.MAX_SIZE) int size) {

    List<UserResponse> users =
        PageSlice.slice(
            userService.getAllUsers().stream().map(UserResponse::from).toList(), page, size);
    return ResponseEntity.ok(users);
  }

  /**
   * Returns the user with the given id, or 404 when no such user exists.
   *
   * @param userId id of the user to look up
   * @return the user
   * @throws ResponseStatusException with 404 when no user matches the id
   */
  @Operation(summary = "Returns the user with the given id, or 404 when no such user exists")
  @GetMapping(value = "/{userId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<UserResponse> getUser(
      @PathVariable("userId") @NotBlank @Size(max = 100) String userId) {

    return ResponseEntity.ok(
        userService
            .findUserById(userId)
            .map(UserResponse::from)
            .orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + userId)));
  }

  /**
   * Returns the user with the given username, or 404 when no such user exists.
   *
   * @param username username of the user to look up
   * @return the user
   * @throws ResponseStatusException with 404 when no user matches the username
   */
  @Operation(summary = "Returns the user with the given username, or 404 when no such user exists")
  @GetMapping(value = "/by-username/{username}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<UserResponse> getUserByUsername(
      @PathVariable("username") @NotBlank @Size(max = 20) String username) {

    return ResponseEntity.ok(
        userService
            .findUserByUsername(username)
            .map(UserResponse::from)
            .orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + username)));
  }

  /**
   * Creates the user from a validated command and responds 201 with the created user and the
   * resource Location. The command carries no id or roles: both are server-owned.
   *
   * @param command the validated creation command
   * @return the 201 response carrying the created user
   */
  @Operation(
      summary =
          "Creates the user from a validated command and responds 201 with the created user and the")
  @PostMapping
  public ResponseEntity<UserResponse> createUser(@Valid @RequestBody CreateUserCommand command) {

    User createdUser =
        userService.createUser(new User(command.username(), command.email(), command.password()));
    URI resourceLocation = URI.create(USERS_BASE_PATH + "/" + createdUser.getUserId());
    return ResponseEntity.created(resourceLocation).body(UserResponse.from(createdUser));
  }

  /**
   * Deletes the user with the given id and responds 204.
   *
   * @param userId id of the user to delete
   * @return the 204 response
   */
  @Operation(summary = "Deletes the user with the given id and responds 204")
  @PreAuthorize("hasRole('ADMIN')")
  @DeleteMapping(value = "/{userId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Void> deleteUser(
      @PathVariable("userId") @NotBlank @Size(max = 100) String userId) {

    // SEC-12: admin-only mutation, enforced by the roles claim bound by
    // JwtAuthFilter (defense in depth behind the gateway, which already
    // forbids external DELETEs).
    userService.removeUser(userId);
    return ResponseEntity.noContent().build();
  }
}
