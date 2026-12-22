package com.platform.dotsandboxes.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * The user of the platform as the user service reports it. Wire contract: the four-key JSON
 * creator and the plain three-argument constructor must not change.
 */
@Data
public class User {

  /**
   * The id of the user.
   */
  private String userId;

  /**
   * The display name of the user.
   */
  private String username;

  /**
   * The email address of the user.
   */
  private String email;

  /**
   * The password of the user, only ever carried by the user service itself.
   */
  private String password;

  /**
   * Constructs the user without an id, used when the id is not needed yet.
   *
   * @param username the display name of the user
   * @param email the email address of the user
   * @param password the password of the user
   */
  public User(String username, String email, String password) {

    this.username = username;
    this.email = email;
    this.password = password;
  }

  /**
   * Constructs the user from all four of its fields; the JSON creator of the wire contract.
   *
   * @param userId the id of the user
   * @param username the display name of the user
   * @param email the email address of the user
   * @param password the password of the user
   */
  @JsonCreator
  public User(
      @JsonProperty("userId") String userId,
      @JsonProperty("username") String username,
      @JsonProperty("email") String email,
      @JsonProperty("password") String password) {

    this.userId = userId;
    this.username = username;
    this.email = email;
    this.password = password;
  }
}
