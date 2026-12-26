package com.platform.dotsandboxes.client;

import com.platform.dotsandboxes.dto.User;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * Declarative HTTP client for the user service: resolving a player by id, the one call the
 * dots-and-boxes services make. Wire contract: the path and payload must not change.
 */
@HttpExchange
@FunctionalInterface
public interface UserServiceClient {

  /**
   * Loads one user by their id.
   *
   * @param id the id of the user to load
   * @return the user with the given id,
   */
  @GetExchange("/api/v1/users/{id}")
  User findById(@PathVariable String id);
}
