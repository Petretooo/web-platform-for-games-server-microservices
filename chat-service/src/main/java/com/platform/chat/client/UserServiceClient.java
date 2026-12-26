package com.platform.chat.client;

import com.platform.chat.dto.User;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * Declarative HTTP client for the user service: resolving the verified handshake principal's
 * username to a user id for chat room membership checks (CHAT-02).
 */
@HttpExchange
@FunctionalInterface
public interface UserServiceClient {

  /**
   * Loads one user by username.
   *
   * @param username the username to load
   * @return the user,
   */
  @GetExchange("/api/v1/users/by-username/{username}")
  User findByUsername(@PathVariable String username);
}
