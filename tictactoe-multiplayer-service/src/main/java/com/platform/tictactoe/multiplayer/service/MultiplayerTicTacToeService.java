package com.platform.tictactoe.multiplayer.service;

import com.platform.tictactoe.multiplayer.dto.LobbyDto;
import com.platform.tictactoe.multiplayer.dto.TicTacToeDto;
import com.platform.tictactoe.multiplayer.dto.TicTacToeResultDto;

/**
 * The multiplayer operations of the tic-tac-toe game: processing a game try received over STOMP and
 * assigning lobby slots to joining and ready players.
 */
public interface MultiplayerTicTacToeService {

  /**
   * Processes one game try: loads the room from the tictactoe game service, then either answers a
   * lobby-only message with the room's first user or posts the try for a game check.
   *
   * @param gameRoomId the id of the room the try belongs to
   * @param message the try received from a client
   * @return the result the room should broadcast
   */
  TicTacToeResultDto processGameTry(String gameRoomId, TicTacToeDto message);

  /**
   * Assigns the sender to a lobby slot according to the sender status and returns the updated lobby
   * message for broadcasting.
   *
   * @param message the lobby message received from a client
   * @return the lobby message with the sender's slot assigned
   */
  LobbyDto assignLobbySlot(LobbyDto message);
}
