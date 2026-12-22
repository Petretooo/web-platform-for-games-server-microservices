package com.platform.tictactoe.repository.game;

import com.platform.tictactoe.model.TicTacToeGame;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * The Spring Data repository persisting the standalone tic-tac-toe games.
 */
@Repository
public interface TicTacToeGameRepository extends JpaRepository<TicTacToeGame, String> {}
