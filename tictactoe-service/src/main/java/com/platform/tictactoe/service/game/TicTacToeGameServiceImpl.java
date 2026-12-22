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
@Transactional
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
  public TicTacToeGame getGame(String id) {

    return this.gameRepository
        .findById(id)
        .orElseThrow(() -> new EntityNotFoundException(GAME_NOT_FOUND_MESSAGE + id));
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void deleteGame(String id) {

    this.gameRepository.deleteById(id);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void updateGameWinner(String id, String username) {

    TicTacToeGame game =
        this.gameRepository
            .findById(id)
            .orElseThrow(() -> new EntityNotFoundException(GAME_NOT_FOUND_MESSAGE + id));
    game.setWinnerUsername(username);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public List<TicTacToeGame> getAllGames() {

    return this.gameRepository.findAll();
  }
}
