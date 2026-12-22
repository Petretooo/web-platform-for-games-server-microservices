package com.platform.hangman.service.gameroom;

import com.platform.hangman.dto.GameRoomInfoDto;
import com.platform.hangman.dto.GameRoomPlayerDto;
import com.platform.hangman.dto.GameRoomTryDto;
import com.platform.hangman.model.HangmanGameRoom;
import java.util.List;

/**
 * The contract for the multiplayer hangman rooms: listing and reading them, creating and deleting
 * them, joining and leaving them, and mapping a room to its wire state.
 */
public interface HangmanGameRoomService {

  /**
   * Returns every room still open for play.
   *
   * @return the list of active rooms
   */
  List<HangmanGameRoom> getAllRooms();

  /**
   * Returns one room by its id.
   *
   * @param gameRoomId the id of the room to load
   * @return the room with the given id, or null when no room matches
   */
  HangmanGameRoom getGameRoom(String gameRoomId);

  /**
   * Creates one new open room for the given name, together with its empty game.
   *
   * @param gameRoomName the display name of the room to create
   * @return the created room
   */
  HangmanGameRoom createHangmanGameRoom(String gameRoomName);

  /**
   * Deletes one room by its id.
   *
   * @param gameRoomId the id of the room to delete
   */
  void deleteGameRoom(String gameRoomId);

  /**
   * Adds the second player to the room, creating the player's game.
   *
   * @param gameRoomId the id of the room to join
   * @param secondPlayerId the id of the player joining the room
   * @return whether the second player was added
   */
  boolean addSecondPlayer(String gameRoomId, String secondPlayerId);

  /**
   * Returns the full wire state of one room, with both players resolved from the user service.
   *
   * @param gameRoomId the id of the room to read
   * @return the room state
   */
  GameRoomInfoDto getGameRoomInfo(String gameRoomId);

  /**
   * Records one try inside the room and returns the updated room state.
   *
   * @param gameRoomId the id of the room the try is made in
   * @param message the try that was made
   * @return the updated room state
   */
  GameRoomInfoDto makeTry(String gameRoomId, GameRoomTryDto message);

  /**
   * Adds the player of the payload to the room, joining both players when the room is full.
   *
   * @param roomPlayerDto the room and the player joining it
   */
  void joinGameRoom(GameRoomPlayerDto roomPlayerDto);

  /**
   * Removes the player of the payload from the room.
   *
   * @param roomPlayerDto the room and the player leaving it
   */
  void leaveGameRoom(GameRoomPlayerDto roomPlayerDto);

  /**
   * Maps one room to its wire state, resolving both players from the user service.
   *
   * @param room the room to map
   * @return the room state for the wire
   */
  GameRoomInfoDto mapGameRoomToDto(HangmanGameRoom room);
}
