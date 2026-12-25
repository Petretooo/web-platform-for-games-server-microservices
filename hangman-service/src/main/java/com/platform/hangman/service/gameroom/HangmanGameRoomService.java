package com.platform.hangman.service.gameroom;

import com.platform.hangman.dto.GameRoomInfoDto;
import com.platform.hangman.dto.GameRoomTryDto;
import com.platform.hangman.dto.HangmanPlayerDto;
import com.platform.hangman.model.HangmanGameRoom;
import java.util.List;

/**
 * The contract for the multiplayer hangman rooms: listing and reading them, creating and deleting
 * them, joining and leaving them, and mapping a room to its wire state.
 */
public interface HangmanGameRoomService {

  /**
   * Returns every active room.
   *
   * @return the active rooms
   */
  List<HangmanGameRoom> getAllRooms();

  /**
   * Creates one room with a random word from the pool.
   *
   * @param gameRoomName the name of the room to create
   * @return the created room
   */
  HangmanGameRoom createRoom(String gameRoomName);

  /**
   * Deletes one room by its id.
   *
   * @param gameRoomId the id of the room to delete
   */
  void deleteRoom(String gameRoomId);

  /**
   * Returns one room by its id.
   *
   * @param gameRoomId the id of the room to read
   * @return the room with the given id
   */
  HangmanGameRoom getRoom(String gameRoomId);

  /**
   * Returns one room by its id under a pessimistic write lock (GAME-11), for write paths that
   * must serialize against concurrent joins, tries and finalizations on the same room.
   *
   * @param gameRoomId the id of the room to read
   * @return the room with the given id
   * @throws jakarta.persistence.EntityNotFoundException when no room matches the id
   */
  HangmanGameRoom getRoomForUpdate(String gameRoomId);

  /**
   * Returns the full wire state of one room, with both players resolved from the user service.
   *
   * @param gameRoomId the id of the room to read
   * @return the room state
   */
  GameRoomInfoDto getRoomInfo(String gameRoomId);

  /**
   * Records one try inside the room and returns the updated room state.
   *
   * @param gameRoomId the id of the room the try is made in
   * @param message the try that was made
   * @return the updated room state
   */
  GameRoomInfoDto recordTry(String gameRoomId, GameRoomTryDto message);

  /**
   * Adds the player of the payload to the room, joining both players when the room is full.
   *
   * @param roomPlayerDto the room and the player joining it
   */
  void joinRoom(HangmanPlayerDto roomPlayerDto);

  /**
   * Removes the player of the payload from the room.
   *
   * @param roomPlayerDto the room and the player leaving it
   */
  void leaveRoom(HangmanPlayerDto roomPlayerDto);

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
   * Maps one room to its wire state, resolving both players from the user service.
   *
   * @param room the room to map
   * @return the room state for the wire
   */
  GameRoomInfoDto toGameRoomInfoDto(HangmanGameRoom room);
}
