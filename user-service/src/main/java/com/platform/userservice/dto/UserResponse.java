package com.platform.userservice.dto;

import com.platform.userservice.model.User;
import com.platform.userservice.util.RoleEnum;
import java.util.List;

/**
 * The public user representation returned by the user API (API-01).
 * Immutable and built by an explicit mapper from the persisted
 * {@link User}; the password hash never leaves the service on this
 * shape (only the internal {@link UserCredentialsDto} carries it).
 *
 * @param userId generated UUID identifying the account
 * @param username unique login name
 * @param email unique email address
 * @param roles the account's roles
 */
public record UserResponse(String userId, String username, String email, List<RoleResponse> roles) {

  /**
   * Defensive copy: the caller's list must not be able to mutate this immutable representation
   * after construction.
   */
  public UserResponse {
    roles = roles == null ? List.of() : List.copyOf(roles);
  }

  /**
   * One role of the account.
   *
   * @param roleId generated UUID identifying the role
   * @param role the role name
   */
  public record RoleResponse(String roleId, RoleEnum role) {}

  /**
   * Maps a persisted user to its public representation.
   *
   * @param user the account to map
   * @return the public representation, without the password hash
   */
  public static UserResponse from(User user) {

    List<RoleResponse> roles =
        user.getRoles().stream()
            .map(role -> new RoleResponse(role.getRoleId(), role.getRole()))
            .toList();
    return new UserResponse(user.getUserId(), user.getUsername(), user.getEmail(), roles);
  }
}
