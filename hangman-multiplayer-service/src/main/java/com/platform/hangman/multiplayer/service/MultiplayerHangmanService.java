package com.platform.hangman.multiplayer.service;

import com.platform.hangman.multiplayer.dto.GameRoomResultsDto;
import com.platform.hangman.multiplayer.dto.GameRoomTryDto;
import com.platform.hangman.multiplayer.dto.LobbyDto;

/**
 * The multiplayer operations of the hangman game: processing a game try received over STOMP and
 * assigning lobby slots to joining and ready players.
 */
public interface MultiplayerHangmanService {

  /**
   * Processes one game try: a lobby-only message (no try payload) is answered with an empty result
   * without calling the game service, a played try loads the room from the hangman game service and
   * is posted for a game check.
   *
   * @param gameRoomId the id of the room the try belongs to
   * @param message the try received from a client
   * @return the result the room should broadcast
   */
  GameRoomResultsDto processTry(String gameRoomId, GameRoomTryDto message);

  /**
   * Assigns the sender to a lobby slot according to the sender status and returns the updated
   * lobby message for broadcasting.
   *
   * @param message the lobby message received from a client
   * @return the lobby message with the sender's slot assigned
   */
  LobbyDto assignLobbySlot(LobbyDto message);
}
