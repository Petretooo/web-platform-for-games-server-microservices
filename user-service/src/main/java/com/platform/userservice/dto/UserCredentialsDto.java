package com.platform.userservice.dto;

import com.platform.userservice.model.Role;
import com.platform.userservice.model.User;
import java.util.Set;

/**
 * INTERNAL transport object carrying the user INCLUDING the password
 * hash, so security-service can run BCrypt authentication against it.
 * Immutable (API-01). Only served on
 * {@code /api/v1/internal/users/**}, which the api-gateway blocks from
 * outside; all service-to-service calls reach it via Eureka.
 *
 * @param userId generated UUID identifying the account
 * @param username unique login name
 * @param email unique email address
 * @param password BCrypt password hash the authentication runs against
 * @param roles roles granted to the account
 */
public record UserCredentialsDto(
    String userId, String username, String email, String password, Set<Role> roles) {

  /**
   * Defensive copy: the caller's set (the persisted user's live roles) must not be able to
   * mutate this immutable transport object after construction.
   */
  public UserCredentialsDto {
    roles = roles == null ? Set.of() : Set.copyOf(roles);
  }

  /**
   * Maps a persisted user to the internal credentials dto.
   *
   * @param user the account to map
   * @return the credentials dto carrying the account, including its password hash
   */
  public static UserCredentialsDto from(User user) {

    return new UserCredentialsDto(
        user.getUserId(), user.getUsername(), user.getEmail(), user.getPassword(), user.getRoles());
  }
}
