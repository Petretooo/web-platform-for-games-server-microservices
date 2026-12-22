package com.platform.tictactoe.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.tictactoe.dto.TicTacToeGameResponse;
import com.platform.tictactoe.model.TicTacToeGame;
import com.platform.tictactoe.service.game.TicTacToeGameService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Unit tests for {@link TicTacToeGameController}: every handler delegates to the game service
 * and hands the result straight back; the creation handler answers CREATED with the new game's id.
 */
@ExtendWith(MockitoExtension.class)
class TicTacToeGameControllerTest {

  private static final String GAME_ID = "game-1";

  @Mock private TicTacToeGameService gameService;

  @InjectMocks private TicTacToeGameController controller;

  @Test
  void testGetGameDelegatesToTheService() {

    TicTacToeGame game = new TicTacToeGame();
    game.setId(GAME_ID);
    when(gameService.getGame(GAME_ID)).thenReturn(game);

    ResponseEntity<TicTacToeGameResponse> response = controller.getGame(GAME_ID);

    verify(gameService).getGame(GAME_ID);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody().id()).isEqualTo(GAME_ID);
  }

  @Test
  void testCreateGameReturnsTheNewGameIdAsCreated() {

    TicTacToeGame game = new TicTacToeGame();
    game.setId(GAME_ID);
    when(gameService.createGame()).thenReturn(game);

    ResponseEntity<String> response = controller.createGame();

    verify(gameService).createGame();
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(response.getBody()).isEqualTo(GAME_ID);
  }

  @Test
  void testGetRunningGamesDelegatesToTheService() {

    List<TicTacToeGame> games = List.of(new TicTacToeGame());
    when(gameService.getAllGames()).thenReturn(games);

    ResponseEntity<List<TicTacToeGameResponse>> response = controller.listGames(1, 20);

    verify(gameService).getAllGames();
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).hasSize(1);
  }
}
