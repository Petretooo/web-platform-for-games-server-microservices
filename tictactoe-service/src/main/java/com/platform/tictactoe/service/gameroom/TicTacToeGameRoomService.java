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
  TicTacToeGameRoom getGameRoom(String gameRoomId);

  /**
   * Creates one new open room for the given name, together with its empty game.
   *
   * @param gameRoomName the display name of the room to create
   * @return the created room
   */
  TicTacToeGameRoom createTicTacToeGameRoom(String gameRoomName);

  /**
   * Deletes one room by its id.
   *
   * @param gameRoomId the id of the room to delete
   */
  void deleteGameRoom(String gameRoomId);

  /**
   * Closes one room by its id, recording the winner's username on its game.
   *
   * @param roomId the id of the room to close
   * @param username the username of the winner, or null for a drawn game
   * @throws jakarta.persistence.EntityNotFoundException when no room matches the id
   */
  void updateGameRoom(String roomId, String username);

  /**
   * Adds the player to the room: the join row is recorded and the first free slot is taken. A
   * player already in the room, or a room that is already full, is left untouched.
   *
   * @param roomPlayerDto the player joining and the room to join
   */
  void joinGameRoom(TicTacToePlayerDto roomPlayerDto);

  /**
   * Removes the player from the room: the join row is deleted and the occupied slot is freed.
   *
   * @param roomPlayerDto the player leaving and the room to leave
   * @throws jakarta.persistence.EntityNotFoundException when no room matches the id
   */
  void leaveGameRoom(TicTacToePlayerDto roomPlayerDto);
}
