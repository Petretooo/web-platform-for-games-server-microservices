package com.platform.dotsandboxes.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.dotsandboxes.dto.GameResponse;
import com.platform.dotsandboxes.model.Game;
import com.platform.dotsandboxes.service.game.GameService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Unit tests for {@link DotsAndBoxesGameController}: every handler delegates to the game service
 * and hands the result straight back; the creation handler returns the id of the created game.
 */
@ExtendWith(MockitoExtension.class)
class DotsAndBoxesGameControllerTest {

  private static final String GAME_ID = "game-1";

  @Mock private GameService gameService;

  @InjectMocks private DotsAndBoxesGameController controller;

  @Test
  void testGetGameDelegatesToTheService() {

    Game game = new Game();
    game.setId(GAME_ID);
    when(gameService.getGame(GAME_ID)).thenReturn(game);

    ResponseEntity<GameResponse> response = controller.getGame(GAME_ID);

    verify(gameService).getGame(GAME_ID);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody().id()).isEqualTo(GAME_ID);
  }

  @Test
  void testCreateGameReturnsTheIdOfTheCreatedGame() {

    Game game = new Game();
    game.setId(GAME_ID);
    when(gameService.createGame()).thenReturn(game);

    ResponseEntity<String> response = controller.createGame();

    verify(gameService).createGame();
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(response.getBody()).isEqualTo(GAME_ID);
  }

  @Test
  void testGetRunningGamesDelegatesToTheService() {

    List<Game> games = List.of(new Game());
    when(gameService.getAllGames()).thenReturn(games);

    ResponseEntity<List<GameResponse>> response = controller.listGames(1, 20);

    verify(gameService).getAllGames();
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).hasSize(1);
  }
}
