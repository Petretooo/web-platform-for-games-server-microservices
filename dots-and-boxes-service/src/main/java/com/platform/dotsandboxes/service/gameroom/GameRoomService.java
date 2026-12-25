package com.platform.dotsandboxes.service.gameroom;

import com.platform.dotsandboxes.dto.DotsAndBoxesPlayerDto;
import com.platform.dotsandboxes.dto.GameDetailsDto;
import com.platform.dotsandboxes.model.GameRoom;
import java.util.List;

/**
 * The operations on the dots-and-boxes rooms: creating, listing, joining and leaving rooms,
 * closing them and reading the full board state of one room.
 */
public interface GameRoomService {

  /**
   * Reads every room still accepting moves.
   *
   * @return the active rooms
   */
  List<GameRoom> getAllRooms();

  /**
   * Finds one room by its id.
   *
   * @param gameRoomId the id of the room to find
   * @return the room with the given id, null when no such room exists
   */
  GameRoom getRoom(String gameRoomId);

  /**
   * Creates a room with a fresh board. The method name is historical: the room service started as
   * a copy of the tic-tac-toe one and the name never caught up with the game.
   *
   * @param gameRoomName the display name of the room to create
   * @return the created room
   */
  GameRoom createRoom(String gameRoomName);

  /**
   * Deletes the room with the given id.
   *
   * @param gameRoomId the id of the room to delete
   */
  void deleteRoom(String gameRoomId);

  /**
   * Closes the room and records the winner of its game.
   *
   * @param roomId the id of the room to close
   * @param username the username of the winner
   */
  void closeRoom(String roomId, String username);

  /**
   * Adds the player to the room: first free slot when available, no-op when the player is already
   * a member or the room is full.
   *
   * @param roomPlayerDto the room and the player joining it
   */
  void joinRoom(DotsAndBoxesPlayerDto roomPlayerDto);

  /**
   * Removes the player from the room, deletes his join row and hands the turn over when the
   * leaver was the one on turn.
   *
   * @param roomPlayerDto the room and the player leaving it
   */
  void leaveRoom(DotsAndBoxesPlayerDto roomPlayerDto);

  /**
   * Marks a seated player ready (GAME-13): readiness is persisted server-side, and when both
   * players are seated and ready the room transitions WAITING -&gt; READY through the guarded
   * state machine. Illegal events (unknown room, non-member, terminal room) are rejected.
   *
   * @param gameRoomId the id of the room
   * @param userId the id of the player marking themselves ready
   */
  void markReady(String gameRoomId, String userId);

  /**
   * Reads the full board state of one room: every box and every edge with its render data.
   *
   * @param room the room whose board is read
   * @return the board state of the room
   */
  GameDetailsDto getGameDetails(GameRoom room);
}
