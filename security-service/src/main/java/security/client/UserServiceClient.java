package security.client;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;
import security.model.User;

/**
 * Declarative HTTP client for the user service: internal lookups (including the password hash),
 * public lookups by username and user creation, the calls the security service makes. Wire
 * contract: the paths and payloads must not change.
 */
@HttpExchange("/api/v1/users")
public interface UserServiceClient {

  /**
   * Loads one user by username, including the password hash. Only the security service may call
   * this: the api-gateway blocks {@code /internal/**} from outside.
   *
   * @param username the username of the user to load
   * @return the user with the given username
   */
  @GetExchange("/internal/{username}")
  User findInternalByUsername(@PathVariable String username);

  /**
   * Loads one user by username, without the password hash.
   *
   * @param username the username of the user to load
   * @return the user with the given username, or {@code null} when the service answers an empty
   *     200
   */
  @GetExchange("/{username}")
  User findByUsername(@PathVariable String username);

  /**
   * Creates one user on the user service.
   *
   * @param user the user to create
   * @return the created user
   */
  @PostExchange
  User create(@RequestBody User user);
}
