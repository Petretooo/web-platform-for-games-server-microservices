package dotsandboxes.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dotsandboxes.model.Game;
import dotsandboxes.service.game.GameService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Unit tests for {@link DotsAndBoxesApi}: every handler delegates to the game service and hands
 * the result straight back; the creation handler returns the id of the created game.
 */
@ExtendWith(MockitoExtension.class)
class DotsAndBoxesApiTest {

  private static final String GAME_ID = "game-1";

  @Mock private GameService gameService;

  @InjectMocks private DotsAndBoxesApi controller;

  @Test
  void testGetGameDelegatesToTheService() {

    Game game = new Game();
    when(gameService.getGame(GAME_ID)).thenReturn(game);

    ResponseEntity<Game> response = controller.getGame(GAME_ID);

    verify(gameService).getGame(GAME_ID);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isSameAs(game);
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

    ResponseEntity<List<Game>> response = controller.getRunningGames();

    verify(gameService).getAllGames();
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isSameAs(games);
  }
}
