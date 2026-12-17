package multiplayer;

import static org.assertj.core.api.Assertions.assertThat;

import multiplayer.service.MultiplayerTicTacToeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.client.RestTemplate;

/**
 * Boots the production tictactoe multiplayer application on a random port with Eureka disabled to
 * prove the real configuration — STOMP WebSocket wiring guarded by the shared JWT handshake
 * interceptor, the multiplayer service and the REST template — assembles cleanly.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "eureka.client.enabled=false")
class TictactoeMultiplayerApplicationTest {

  @Autowired private MultiplayerTicTacToeService multiplayerTicTacToeService;

  @Autowired private RestTemplate restTemplate;

  @Test
  void testApplicationContextAssemblesTheMultiplayerWiring() {

    assertThat(multiplayerTicTacToeService).isNotNull();
    assertThat(restTemplate).isNotNull();
  }
}
