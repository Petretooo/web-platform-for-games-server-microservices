package com.platform.dotsandboxes.multiplayer.service;

import com.platform.dotsandboxes.multiplayer.dto.DotsAndBoxesDto;
import com.platform.dotsandboxes.multiplayer.dto.DotsAndBoxesResultDto;
import com.platform.dotsandboxes.multiplayer.dto.LobbyDto;

/**
 * The multiplayer operations of the dots-and-boxes game: processing a game try received over STOMP
 * and assigning lobby slots to joining and ready players.
 */
public interface MultiplayerDotsAndBoxesService {

  /**
   * Processes one game try: loads the room from the dots-and-boxes game service, then either
   * answers a lobby-only message with the room's first user or posts the try for a game check.
   *
   * @param gameRoomId the id of the room the try belongs to
   * @param message the try received from a client
   * @return the result the room should broadcast
   */
  DotsAndBoxesResultDto processTry(String gameRoomId, DotsAndBoxesDto message);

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
