package com.platform.dotsandboxes.service.game;

import com.platform.dotsandboxes.model.Game;
import java.util.List;

/**
 * The persistence operations on the dots-and-boxes games: a game is created with its full board
 * (boxes and edges), read, updated and deleted.
 */
public interface GameService {

  /**
   * Creates a game with its full board of boxes and edges.
   *
   * @return the created game
   */
  Game createGame();

  /**
   * Finds one game by its id.
   *
   * @param gameId the id of the game to find
   * @return the game with the given id
   */
  Game getGame(String gameId);

  /**
   * Deletes the game with the given id.
   *
   * @param gameId the id of the game to delete
   */
  void deleteGame(String gameId);

  /**
   * Records the winner of one game.
   *
   * @param gameId the id of the game to update
   * @param username the username of the winner
   */
  void updateGameWinner(String gameId, String username);

  /**
   * Reads every stored game.
   *
   * @return all games
   */
  List<Game> getAllGames();
}
