package com.platform.tictactoe.repository.gameuser;

import com.platform.tictactoe.model.TicTacToeGameUser;
import com.platform.tictactoe.model.TicTacToeGameUserId;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * The Spring Data repository persisting the user-to-game join rows.
 *
 * <p>P1 fix: enables explicit deletion of tictactoe_game_user join rows when a player leaves. The
 * old code tried Set&lt;User&gt;.remove(user) - a type-mismatch no-op - so join rows leaked
 * forever.
 */
public interface TicTacToeGameUserRepository
    extends JpaRepository<TicTacToeGameUser, TicTacToeGameUserId> {}
