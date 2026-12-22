package com.platform.chat.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Minimal user identity resolved from the user service for chat membership checks: only the id
 * and username the chat service needs.
 */
@Setter
@Getter
@NoArgsConstructor
public class User {

  private String userId;

  private String username;

  @JsonCreator
  public User(@JsonProperty("userId") String userId, @JsonProperty("username") String username) {
    this.userId = userId;
    this.username = username;
  }
}
