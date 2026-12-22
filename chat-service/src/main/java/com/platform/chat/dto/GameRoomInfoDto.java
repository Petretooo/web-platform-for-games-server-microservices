package com.platform.chat.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Minimal hangman room identity for chat membership checks: only the two player slots.
 */
@Setter
@Getter
@NoArgsConstructor
public class GameRoomInfoDto {

  private String gameRoomId;

  private RoomUserDto firstUser;

  private RoomUserDto secondUser;

  public GameRoomInfoDto(
      @JsonProperty("gameRoomId") String gameRoomId,
      @JsonProperty("firstUser") RoomUserDto firstUser,
      @JsonProperty("secondUser") RoomUserDto secondUser) {
    this.gameRoomId = gameRoomId;
    this.firstUser = firstUser;
    this.secondUser = secondUser;
  }
}
