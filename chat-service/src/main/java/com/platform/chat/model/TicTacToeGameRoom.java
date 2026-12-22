package com.platform.chat.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Minimal tic-tac-toe room identity for chat membership checks: only the two player slots.
 */
@Setter
@Getter
@NoArgsConstructor
public class TicTacToeGameRoom {

  private String gameRoomId;

  private String firstUser;

  private String secondUser;

  public TicTacToeGameRoom(
      @JsonProperty("gameRoomId") String gameRoomId,
      @JsonProperty("firstUser") String firstUser,
      @JsonProperty("secondUser") String secondUser) {
    this.gameRoomId = gameRoomId;
    this.firstUser = firstUser;
    this.secondUser = secondUser;
  }
}
