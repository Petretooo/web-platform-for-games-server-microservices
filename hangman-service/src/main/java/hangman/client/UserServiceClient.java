package hangman.client;

import hangman.dto.User;
import java.util.List;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * Declarative HTTP client for the user service: resolving a player by username or by id and
 * listing every user, the calls the hangman services make. Wire contract: the paths and payloads
 * must not change.
 */
@HttpExchange("/api/v1/users")
public interface UserServiceClient {

  /**
   * Loads one user by their username.
   *
   * @param username the username of the user to load
   * @return the user with the given username, or {@code null} when the service answers an empty
   *     200
   */
  @GetExchange("/{username}")
  User findByUsername(@PathVariable String username);

  /**
   * Loads one user by their id.
   *
   * @param id the id of the user to load
   * @return the user with the given id, or {@code null} when the service answers an empty 200
   */
  @GetExchange("/id/{id}")
  User findById(@PathVariable String id);

  /**
   * Lists every user of the platform.
   *
   * @return all users
   */
  @GetExchange
  List<User> findAll();
}
