package com.platform.chat.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Minimal hangman player slot for chat membership checks: only the user id.
 */
@Setter
@Getter
@NoArgsConstructor
public class RoomUserDto {

  private String userId;

  public RoomUserDto(@JsonProperty("userId") String userId) {
    this.userId = userId;
  }
}
