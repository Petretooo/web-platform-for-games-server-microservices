package com.platform.security.client;

import com.platform.security.model.User;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/**
 * Declarative HTTP client for the user service: internal lookups (including the password hash),
 * public lookups by username and user creation, the calls the security service makes. Wire contract: the paths and payloads must not change.
 */
@HttpExchange
public interface UserServiceClient {

  /**
   * Loads one user by username, including the password hash. Only the security service may call
   * this: the api-gateway blocks {@code /api/v1/internal/**} from outside.
   *
   * @param username the username of the user to load
   * @return the user with the given username
   */
  @GetExchange("/api/v1/internal/users/by-username/{username}")
  User findInternalByUsername(@PathVariable String username);

  /**
   * Loads one user by username, without the password hash.
   *
   * @param username the username of the user to load
   * @return the user with the given username
   * @throws HttpStatusCodeException with 404 when no user matches the username (API-03)
   */
  @GetExchange("/api/v1/users/by-username/{username}")
  User findByUsername(@PathVariable String username);

  /**
   * Whether a client failure is a 404 not-found (the user does not exist) rather than an
   * upstream outage.
   *
   * @param exception the failure raised by a user-service call
   * @return true when the user service answered 404
   */
  static boolean isNotFound(HttpStatusCodeException exception) {

    return exception.getStatusCode() == HttpStatus.NOT_FOUND;
  }

  /**
   * Creates one user on the user service.
   *
   * @param user the user to create
   * @return the created user
   */
  @PostExchange("/api/v1/users")
  User createUser(@RequestBody User user);
}
