package userserivice.api;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import userserivice.dto.UserCredentialsDto;
import userserivice.model.User;
import userserivice.service.user.UserService;

/**
 * REST surface of the user service: user lookup by username or id, the internal credential
 * endpoints security-service authenticates against, user creation and deletion. The endpoints stay
 * thin — they parse the request, delegate to the user service and map the result to a response;
 * a missing user is a 200 with an empty body, the contract callers rely on.
 */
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
   * Returns the user with the given username, or an empty 200 response when no such user exists.
   *
   * @param username username of the user to look up
   * @return the user, or an empty 200 response
   */
  @GetMapping(value = "/{username}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<User> getUser(@PathVariable("username") String username) {

    Optional<User> user = userService.findUserByName(username);
    return presentOrEmpty(user);
  }

  /**
   * Returns the user with the given id, or an empty 200 response when no such user exists.
   *
   * @param id id of the user to look up
   * @return the user, or an empty 200 response
   */
  @GetMapping(value = "/id/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<User> getUserById(@PathVariable("id") String id) {

    Optional<User> user = userService.findUserById(id);
    return presentOrEmpty(user);
  }

  /**
   * INTERNAL: returns the user INCLUDING the password hash for BCrypt authentication in
   * security-service. The api-gateway blocks /api/v1/users/internal/** from outside; only
   * service-to-service calls (via Eureka) can reach these endpoints.
   *
   * @param username username of the user whose credentials are requested
   * @return the credentials dto, or an empty 200 response
   */
  @GetMapping(value = "/internal/{username}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<UserCredentialsDto> getUserCredentials(
      @PathVariable("username") String username) {

    Optional<User> user = userService.findUserByName(username);
    Optional<UserCredentialsDto> credentials = user.map(UserCredentialsDto::from);
    return presentOrEmpty(credentials);
  }

  /**
   * INTERNAL: returns the user with the given id INCLUDING the password hash for BCrypt
   * authentication in security-service; see {@link #getUserCredentials(String)} for the access
   * rules.
   *
   * @param id id of the user whose credentials are requested
   * @return the credentials dto, or an empty 200 response
   */
  @GetMapping(value = "/internal/id/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<UserCredentialsDto> getUserCredentialsById(@PathVariable("id") String id) {

    Optional<User> user = userService.findUserById(id);
    Optional<UserCredentialsDto> credentials = user.map(UserCredentialsDto::from);
    return presentOrEmpty(credentials);
  }

  /**
   * Returns all users.
   *
   * @return every persisted user
   */
  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<User>> getAll() {

    List<User> users = userService.getAllUsers();
    ResponseEntity<List<User>> response = ResponseEntity.ok(users);
    return response;
  }

  /**
   * Creates the user and responds 201 with the created user and the collection Location.
   *
   * @param user the user to create
   * @return the 201 response carrying the created user
   */
  @PostMapping
  public ResponseEntity<User> createUser(@RequestBody User user) {

    User createdUser = userService.createUser(user);
    URI collectionLocation = URI.create(USERS_BASE_PATH);
    ResponseEntity<User> response = ResponseEntity.created(collectionLocation).body(createdUser);
    return response;
  }

  /**
   * Deletes the user with the given id and responds 204.
   *
   * @param userId id of the user to delete
   * @return the 204 response
   */
  @DeleteMapping(value = "/{userId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Void> deleteUser(@PathVariable("userId") String userId) {

    userService.remove(userId);
    ResponseEntity<Void> response = ResponseEntity.noContent().build();
    return response;
  }

  /**
   * Builds the 200 response for a lookup: the value when present, an empty body when absent — the
   * historical contract callers rely on for missing users.
   *
   * @param value the lookup result
   * @param <T> the payload type
   * @return a 200 response carrying the value, or empty when absent
   */
  private static <T> ResponseEntity<T> presentOrEmpty(Optional<T> value) {

    boolean valuePresent = value.isPresent();
    if (!valuePresent) {
      return ResponseEntity.ok(null);
    }

    T payload = value.get();
    ResponseEntity<T> response = ResponseEntity.ok(payload);
    return response;
  }
}
