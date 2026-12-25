package com.platform.tictactoe.service.gameroom;

import com.platform.tictactoe.dto.TicTacToePlayerDto;
import com.platform.tictactoe.model.TicTacToeGameRoom;
import java.util.List;

/**
 * The contract for the tic-tac-toe game rooms: listing and reading them, creating and deleting
 * them, closing a room by recording the winner's username, and joining and leaving a room.
 */
public interface TicTacToeGameRoomService {

  /**
   * Returns every room still open for play.
   *
   * @return the list of active rooms
   */
  List<TicTacToeGameRoom> getAllRooms();

  /**
   * Returns one room by its id.
   *
   * @param gameRoomId the id of the room to load
   * @return the room with the given id, or null when no room matches
   */
  TicTacToeGameRoom getRoom(String gameRoomId);

  /**
   * Returns one room by its id under a pessimistic write lock (GAME-11), for write paths that
   * must serialize against concurrent joins, moves and closes on the same room.
   *
   * @param gameRoomId the id of the room to load
   * @return the room with the given id
   * @throws jakarta.persistence.EntityNotFoundException when no room matches the id
   */
  TicTacToeGameRoom getRoomForUpdate(String gameRoomId);

  /**
   * Creates one new open room for the given name, together with its empty game.
   *
   * @param gameRoomName the display name of the room to create
   * @return the created room
   */
  TicTacToeGameRoom createRoom(String gameRoomName);

  /**
   * Deletes one room by its id.
   *
   * @param gameRoomId the id of the room to delete
   */
  void deleteRoom(String gameRoomId);

  /**
   * Closes one room by its id, recording the winner's username on its game.
   *
   * @param roomId the id of the room to close
   * @param username the username of the winner, or null for a drawn game
   * @throws jakarta.persistence.EntityNotFoundException when no room matches the id
   */
  void closeRoom(String roomId, String username);

  /**
   * Adds the player to the room: the join row is recorded and the first free slot is taken. A
   * player already in the room, or a room that is already full, is left untouched.
   *
   * @param roomPlayerDto the player joining and the room to join
   */
  void joinRoom(TicTacToePlayerDto roomPlayerDto);

  /**
   * Removes the player from the room: the join row is deleted and the occupied slot is freed.
   *
   * @param roomPlayerDto the player leaving and the room to leave
   * @throws jakarta.persistence.EntityNotFoundException when no room matches the id
   */
  void leaveRoom(TicTacToePlayerDto roomPlayerDto);

  /**
   * Marks a seated player ready (GAME-13): readiness is persisted server-side, and when both
   * players are seated and ready the room transitions WAITING -&gt; READY through the guarded
   * state machine. Illegal events (unknown room, non-member, terminal room) are rejected.
   *
   * @param gameRoomId the id of the room
   * @param userId the id of the player marking themselves ready
   */
  void markReady(String gameRoomId, String userId);
}
