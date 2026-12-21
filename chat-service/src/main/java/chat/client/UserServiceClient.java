package chat.client;

import chat.dto.User;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * Declarative HTTP client for the user service: resolving the verified handshake principal's
 * username to a user id for chat room membership checks (CHAT-02).
 */
@HttpExchange("/api/v1/users")
public interface UserServiceClient {

  /**
   * Loads one user by username.
   *
   * @param username the username to load
   * @return the user, or {@code null} when the service answers an empty 200
   */
  @GetExchange("/{username}")
  User findByUsername(@PathVariable String username);
}
