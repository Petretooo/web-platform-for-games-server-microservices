package com.platform.dotsandboxes.multiplayer.client;

import com.platform.dotsandboxes.multiplayer.dto.User;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * Declarative HTTP client for the user service: resolving the verified handshake principal's
 * username to a user id, so STOMP handlers bind sender ids server-side (SEC-02) instead of
 * trusting client-supplied sender fields.
 */
@HttpExchange
public interface UserServiceClient {

  /**
   * Loads one user by username.
   *
   * @param username the username to load
   * @return the user,
   */
  @GetExchange("/api/v1/users/by-username/{username}")
  User findByUsername(@PathVariable String username);

  /**
   * Loads one user by id, to resolve a persisted room slot to its username.
   *
   * @param id the id of the user to load
   * @return the user with the given id
   */
  @GetExchange("/api/v1/users/{id}")
  User findById(@PathVariable String id);
}
