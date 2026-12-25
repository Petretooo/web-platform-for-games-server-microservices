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
   * Applies the sender's lobby event (GAME-13) against the persisted room state and returns a
   * lobby message rebuilt from the server-side room for broadcasting: JOIN seats the sender via
   * the game service, READY persists readiness there, and any other status re-reads the room so
   * a reconnect restores the authoritative lobby state.
   *
   * @param gameRoomId the id of the room the lobby message belongs to
   * @param message the lobby message received from a client
   * @return the lobby message rebuilt from the persisted room state
   */
  LobbyDto assignLobbySlot(String gameRoomId, LobbyDto message);
}
