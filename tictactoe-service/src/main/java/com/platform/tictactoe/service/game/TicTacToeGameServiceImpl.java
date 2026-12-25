package com.platform.tictactoe.service.game;

import com.platform.tictactoe.model.TicTacToeGame;
import com.platform.tictactoe.repository.game.TicTacToeGameRepository;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The persistence operations on the standalone tic-tac-toe games, backed by the game repository.
 */
@Service
@Transactional(readOnly = true)
public class TicTacToeGameServiceImpl implements TicTacToeGameService {

  /**
   * The message of the error raised for an unknown game id.
   */
  private static final String GAME_NOT_FOUND_MESSAGE = "Game not found: ";

  /**
   * The repository persisting the games.
   */
  private final TicTacToeGameRepository gameRepository;

  /**
   * Constructs the game service over the game repository.
   *
   * @param gameRepository the repository persisting the games
   */
  public TicTacToeGameServiceImpl(TicTacToeGameRepository gameRepository) {

    this.gameRepository = gameRepository;
  }

  /**
   * {@inheritDoc}
   */
  @Transactional
  @Override
  public TicTacToeGame createGame() {

    TicTacToeGame game = new TicTacToeGame();
    this.gameRepository.save(game);
    return game;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public TicTacToeGame getGame(String gameId) {

    return this.gameRepository
        .findById(gameId)
        .orElseThrow(() -> new EntityNotFoundException(GAME_NOT_FOUND_MESSAGE + gameId));
  }

  /**
   * {@inheritDoc}
   */
  @Transactional
  @Override
  public TicTacToeGame getGameForUpdate(String gameId) {

    TicTacToeGame game = this.gameRepository.findByIdForUpdate(gameId);
    if (game == null) {
      throw new EntityNotFoundException(GAME_NOT_FOUND_MESSAGE + gameId);
    }
    return game;
  }

  /**
   * {@inheritDoc}
   */
  @Transactional
  @Override
  public void deleteGame(String gameId) {

    this.gameRepository.deleteById(gameId);
  }

  /**
   * {@inheritDoc}
   */
  @Transactional
  @Override
  public void updateGameWinner(String gameId, String username) {

    TicTacToeGame game =
        this.gameRepository
            .findById(gameId)
            .orElseThrow(() -> new EntityNotFoundException(GAME_NOT_FOUND_MESSAGE + gameId));
    game.setWinnerUsername(username);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public List<TicTacToeGame> getAllGames() {

    return this.gameRepository.findAllWithUsers();
  }
}
