package userserivice.api;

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
import platform.common.api.PageSlice;
import userserivice.dto.CreateUserCommand;
import userserivice.dto.UserCredentialsDto;
import userserivice.dto.UserResponse;
import userserivice.model.User;
import userserivice.service.user.UserService;

/**
 * REST surface of the user service: user lookup by username or id, the
 * internal credential endpoints security-service authenticates against,
 * user creation and deletion. The endpoints stay thin — they parse and
 * validate the request (API-01: command/response DTOs, never the
 * persistence entity on the wire), delegate to the user service and map
 * the result to a response; a missing user is a 404 (API-03),
 * the contract callers rely on.
 */
@Validated
@RestController
@RequestMapping(UserApi.USERS_BASE_PATH)
public class UserApi {

  /**
   * Base path of the user collection; also the Location of a created user.
   */
  static final String USERS_BASE_PATH = "/api/v1/users";

  /**
   * User service performing the account operations.
   */
  private final UserService userService;

  /**
   * Constructs the user API over the user service.
   *
   * @param userService the service performing the account operations
   */
  public UserApi(UserService userService) {
    this.userService = userService;
  }

  /**
   * Returns the user with the given username, or 404 when no such user exists (API-03: no more
   * null 200s).
   *
   * @param username username of the user to look up
   * @return the user
   * @throws ResponseStatusException with 404 when no user matches the username
   */
  @GetMapping(value = "/{username}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<UserResponse> getUser(
      @PathVariable("username") @NotBlank @Size(max = 20) String username) {

    return ResponseEntity.ok(
        userService
            .findUserByName(username)
            .map(UserResponse::from)
            .orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + username)));
  }

  /**
   * Returns the user with the given id, or 404 when no such user exists.
   *
   * @param id id of the user to look up
   * @return the user
   * @throws ResponseStatusException with 404 when no user matches the id
   */
  @GetMapping(value = "/id/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<UserResponse> getUserById(
      @PathVariable("id") @NotBlank @Size(max = 100) String id) {

    return ResponseEntity.ok(
        userService
            .findUserById(id)
            .map(UserResponse::from)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + id)));
  }

  /**
   * INTERNAL: returns the user INCLUDING the password hash for BCrypt authentication in
   * security-service. The api-gateway blocks /api/v1/users/internal/** from outside; only
   * service-to-service calls (via Eureka) can reach these endpoints.
   *
   * @param username username of the user whose credentials are requested
   * @return the credentials dto
   * @throws ResponseStatusException with 404 when no user matches the username
   */
  @GetMapping(value = "/internal/{username}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<UserCredentialsDto> getUserCredentials(
      @PathVariable("username") @NotBlank @Size(max = 20) String username) {

    return ResponseEntity.ok(
        userService
            .findUserByName(username)
            .map(UserCredentialsDto::from)
            .orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + username)));
  }

  /**
   * INTERNAL: returns the user with the given id INCLUDING the password hash for BCrypt
   * authentication in security-service; see {@link #getUserCredentials(String)} for the access
   * rules.
   *
   * @param id id of the user whose credentials are requested
   * @return the credentials dto
   * @throws ResponseStatusException with 404 when no user matches the id
   */
  @GetMapping(value = "/internal/id/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<UserCredentialsDto> getUserCredentialsById(
      @PathVariable("id") @NotBlank @Size(max = 100) String id) {

    return ResponseEntity.ok(
        userService
            .findUserById(id)
            .map(UserCredentialsDto::from)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + id)));
  }

  /**
   * Returns one bounded page of users (API-03: {@code page} is 1-based, {@code size} is capped at
   * {@link PageSlice#MAX_SIZE}).
   *
   * @param page the 1-based page number
   * @param size the page size
   * @return the users of the requested page
   */
  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<UserResponse>> getAll(
      @RequestParam(defaultValue = "1") @Min(1) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(PageSlice.MAX_SIZE) int size) {

    List<UserResponse> users =
        PageSlice.slice(
            userService.getAllUsers().stream().map(UserResponse::from).toList(), page, size);
    return ResponseEntity.ok(users);
  }

  /**
   * Creates the user from a validated command and responds 201 with the created user and the
   * collection Location. The command carries no id or roles: both are server-owned.
   *
   * @param command the validated creation command
   * @return the 201 response carrying the created user
   */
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
  @DeleteMapping(value = "/{userId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Void> deleteUser(
      @PathVariable("userId") @NotBlank @Size(max = 100) String userId) {

    // SEC-01 (defense in depth behind the gateway, which already forbids external DELETEs):
    // deletion is an admin mutation and requires a verified principal bound by JwtAuthFilter.
    platform.common.security.AuthenticatedUser.requireUsername();
    userService.remove(userId);
    return ResponseEntity.noContent().build();
  }
}
