package com.platform.tictactoe.service.game;

import com.platform.tictactoe.model.TicTacToeGame;
import java.util.List;

/**
 * The contract for the standalone tic-tac-toe games: creating, reading, deleting them and closing
 * a game by recording the winner's username.
 */
public interface TicTacToeGameService {

  /**
   * Creates one new empty game.
   *
   * @return the created game
   */
  TicTacToeGame createGame();

  /**
   * Returns one game by its id.
   *
   * @param gameId the id of the game to load
   * @return the game with the given id
   * @throws jakarta.persistence.EntityNotFoundException when no game matches the id
   */
  TicTacToeGame getGame(String gameId);

  /**
   * Returns one game by its id under a pessimistic write lock (GAME-11), for write paths that
   * must serialize against concurrent moves on the same game.
   *
   * @param gameId the id of the game to load
   * @return the game with the given id
   * @throws jakarta.persistence.EntityNotFoundException when no game matches the id
   */
  TicTacToeGame getGameForUpdate(String gameId);

  /**
   * Deletes one game by its id.
   *
   * @param gameId the id of the game to delete
   */
  void deleteGame(String gameId);

  /**
   * Closes one game by recording the winner's username on it.
   *
   * @param gameId the id of the game to close
   * @param username the username of the winner
   * @throws jakarta.persistence.EntityNotFoundException when no game matches the id
   */
  void updateGameWinner(String gameId, String username);

  /**
   * Returns every game.
   *
   * @return the list of all games
   */
  List<TicTacToeGame> getAllGames();
}
