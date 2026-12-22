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
  DotsAndBoxesResultDto processGameTry(String gameRoomId, DotsAndBoxesDto message);

  /**
   * Assigns the sender to a lobby slot according to the sender status and returns the updated
   * lobby message for broadcasting.
   *
   * @param message the lobby message received from a client
   * @return the lobby message with the sender's slot assigned
   */
  LobbyDto assignLobbySlot(LobbyDto message);
}
