package com.platform.hangman.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Set;
import lombok.Data;

/**
 * A user of the platform as exchanged with the user service and embedded in room payloads. The
 * five-argument {@code @JsonCreator} constructor is the Jackson wire contract; the three-argument
 * convenience constructor builds a user without an id or ranks.
 */
@Data
public class User {

  /** The id of the user. */
  private String userId;

  /** The username of the user. */
  private String username;

  /** The email of the user. */
  private String email;

  /** The password of the user; never populated on wire payloads. */
  private String password;

  /** The ranks of the user; not part of the persisted user, populated on demand. */
  private transient Set<RankingDto> rank;

  /**
   * Constructs a user without an id and without ranks.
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
   * Constructs a fully populated user; the Jackson wire contract.
   *
   * @param userId the id of the user
   * @param username the username of the user
   * @param email the email of the user
   * @param password the password of the user
   * @param rank the ranks of the user
   */
  @JsonCreator
  public User(
      @JsonProperty("userId") String userId,
      @JsonProperty("username") String username,
      @JsonProperty("email") String email,
      @JsonProperty("password") String password,
      @JsonProperty("rank") Set<RankingDto> rank) {
    this.userId = userId;
    this.username = username;
    this.email = email;
    this.password = password;
    // Defensive copy (CI-04 SpotBugs EI_EXPOSE_REP2).
    if (rank != null) {
      this.rank = Set.copyOf(rank);
    }
  }
}
