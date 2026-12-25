package com.platform.tictactoe.repository.game;

import com.platform.tictactoe.model.TicTacToeGame;
import jakarta.persistence.LockModeType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

/**
 * The Spring Data repository persisting the standalone tic-tac-toe games.
 */
@Repository
public interface TicTacToeGameRepository extends JpaRepository<TicTacToeGame, String> {

  /**
   * Lists every game with its join rows fetched in the same query (DB-05): the EAGER {@code
   * users} collection otherwise costs one extra query per game when listing.
   *
   * @return every game, join rows initialized
   */
  @Query("SELECT DISTINCT g FROM TicTacToeGame g LEFT JOIN FETCH g.users")
  List<TicTacToeGame> findAllWithUsers();

  /**
   * Finds one game by its id under a pessimistic write lock (GAME-11), so a winner recorded by a
   * closing room cannot race a concurrent move on the same game.
   *
   * @param gameId the id of the game to find
   * @return the game with the given id
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT g FROM TicTacToeGame g WHERE g.id = :gameId")
  TicTacToeGame findByIdForUpdate(String gameId);
}
