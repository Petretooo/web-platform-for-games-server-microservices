package tictactoe.client;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import tictactoe.dto.User;

/**
 * Declarative HTTP client for the user service: resolving a player by id, the one call the
 * tictactoe services make. Wire contract: the path and payload must not change.
 */
@HttpExchange("/api/v1/users")
public interface UserServiceClient {

  /**
   * Loads one user by their id.
   *
   * @param id the id of the user to load
   * @return the user with the given id, or {@code null} when the service answers an empty 200
   */
  @GetExchange("/id/{id}")
  User findById(@PathVariable String id);
}
