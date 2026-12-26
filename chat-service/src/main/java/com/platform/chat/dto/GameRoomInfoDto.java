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

  private static RoomUserDto copySlot(RoomUserDto slot) {

    return slot == null ? null : new RoomUserDto(slot.getUserId());
  }

  public GameRoomInfoDto(
      @JsonProperty("gameRoomId") String gameRoomId,
      @JsonProperty("firstUser") RoomUserDto firstUser,
      @JsonProperty("secondUser") RoomUserDto secondUser) {
    this.gameRoomId = gameRoomId;
    // Defensive copies: the slots are mutable DTOs, so the caller's instances
    // must not be able to change this room identity after construction.
    this.firstUser = copySlot(firstUser);
    this.secondUser = copySlot(secondUser);
  }
}
