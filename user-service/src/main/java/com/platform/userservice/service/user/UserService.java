package com.platform.userservice.service.user;

import com.platform.userservice.model.User;
import java.util.List;
import java.util.Optional;

/**
 * Account operations of the platform: creating users with their default role, looking users up by
 * id or username, listing them and deleting them.
 */
public interface UserService {

  /**
   * Creates the user with the default {@code ROLE_USER} role and persists it.
   *
   * @param user the user to create
   * @return the persisted user
   */
  User createUser(User user);

  /**
   * Deletes the user with the given id.
   *
   * @param userId id of the user to delete
   */
  void removeUser(String userId);

  /**
   * Returns all users.
   *
   * @return every persisted user
   */
  List<User> getAllUsers();

  /**
   * Finds the user with the given id.
   *
   * @param userId id of the user to find
   * @return the user when present, empty otherwise
   */
  Optional<User> findUserById(String userId);

  /**
   * Finds the user with the given username.
   *
   * @param username username of the user to find
   * @return the user when present, empty otherwise
   */
  Optional<User> findUserByUsername(String username);
}
