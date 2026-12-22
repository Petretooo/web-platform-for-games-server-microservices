package com.platform.tictactoe.multiplayer;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.tictactoe.multiplayer.client.TicTacToeGameServiceClient;
import com.platform.tictactoe.multiplayer.service.MultiplayerTicTacToeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Boots the production tictactoe multiplayer application on a random port with Eureka disabled to
 * prove the real configuration — STOMP WebSocket wiring guarded by the shared JWT handshake
 * interceptor, the multiplayer service and the declarative game service client — assembles
 * cleanly.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "eureka.client.enabled=false",
      "platform.app.jwtSecret=test-only-jwt-secret-0123456789abcdef0123456789abcdef"
    })
class TicTacToeMultiplayerApplicationTest {

  @Autowired private MultiplayerTicTacToeService multiplayerTicTacToeService;

  @Autowired private TicTacToeGameServiceClient ticTacToeGameServiceClient;

  @Test
  void testApplicationContextAssemblesTheMultiplayerWiring() {

    assertThat(multiplayerTicTacToeService).isNotNull();
    assertThat(ticTacToeGameServiceClient).isNotNull();
  }
}
