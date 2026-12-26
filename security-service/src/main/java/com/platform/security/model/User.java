package com.platform.security.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.platform.security.dto.RankingDto;
import com.platform.security.dto.UserStatsDto;
import java.util.HashSet;
import java.util.Set;
import lombok.Data;

/**
 * The user of the platform as exchanged with the user service: the identity fields, the password
 * hash and the roles. The stats and the ranking sets travel with the wire shape but stay transient
 * for Java serialization.
 */
@Data
public class User {

  /**
   * The id of the user, assigned by the user service.
   */
  private String userId;

  /**
   * The username of the user; unique across the platform.
   */
  private String username;

  /**
   * The email of the user.
   */
  private String email;

  /**
   * The password hash of the user; only the internal endpoint returns it.
   */
  private String password;

  /**
   * The roles granted to the user.
   */
  private Set<Role> roles = new HashSet<>();

  /**
   * The statistics of the user; transient for Java serialization.
   */
  private transient Set<UserStatsDto> userStats;

  /**
   * The ranking of the user; transient for Java serialization.
   */
  private transient Set<RankingDto> rank;

  /**
   * Constructs the user for creation: the identity fields carry the password hash already encoded.
   *
   * @param username the username chosen at sign-up
   * @param email the email chosen at sign-up
   * @param password the encoded password
   */
  public User(String username, String email, String password) {
    this.username = username;
    this.email = email;
    this.password = password;
  }

  /**
   * Constructs the user from the wire shape; the creator of the JSON contract.
   *
   * @param userId the id assigned by the user service
   * @param username the username of the user
   * @param email the email of the user
   * @param password the password hash, present only on the internal endpoint
   * @param roles the roles granted to the user
   * @param userStats the statistics of the user
   * @param rank the ranking of the user
   */
  @JsonCreator
  public User(
      @JsonProperty("userId") String userId,
      @JsonProperty("username") String username,
      @JsonProperty("email") String email,
      @JsonProperty("password") String password,
      @JsonProperty("roles") Set<Role> roles,
      @JsonProperty("userStats") Set<UserStatsDto> userStats,
      @JsonProperty("rank") Set<RankingDto> rank) {
    this.userId = userId;
    this.username = username;
    this.email = email;
    this.password = password;
    // Defensive copies: the deserialized sets must not alias the caller's.
    this.roles = roles == null ? new HashSet<>() : new HashSet<>(roles);
    this.userStats = copySet(userStats);
    this.rank = copySet(rank);
  }

  private static <T> Set<T> copySet(Set<T> set) {

    return set == null ? null : new HashSet<>(set);
  }
}
