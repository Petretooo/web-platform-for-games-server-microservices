package com.platform.tictactoe.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * The user of the platform as returned by the user service. Wire contract: the four-arg
 * {@link JsonCreator} keys and the three-arg constructor must not change.
 */
@Data
public class User {

  /**
   * The id of the user.
   */
  private String userId;

  /**
   * The username of the user.
   */
  private String username;

  /**
   * The email of the user.
   */
  private String email;

  /**
   * The password of the user.
   */
  private String password;

  /**
   * Constructs a user without an id, used where only the credentials travel.
   *
   * @param username the username of the user
   * @param email the email of the user
   * @param password the password of the user
   */
  public User(String username, String email, String password) {

    this.username = username;
    this.email = email;
    this.password = password;
  }

  /**
   * Constructs a user from its full wire representation.
   *
   * @param userId the id of the user
   * @param username the username of the user
   * @param email the email of the user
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
