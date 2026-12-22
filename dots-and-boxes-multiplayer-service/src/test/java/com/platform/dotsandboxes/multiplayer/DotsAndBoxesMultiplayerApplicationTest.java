package com.platform.dotsandboxes.multiplayer;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.dotsandboxes.multiplayer.client.DotsAndBoxesGameServiceClient;
import com.platform.dotsandboxes.multiplayer.service.MultiplayerDotsAndBoxesService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Boots the production dots-and-boxes multiplayer application on a random port with Eureka
 * disabled to prove the real configuration — STOMP WebSocket wiring guarded by the shared JWT
 * handshake interceptor, the multiplayer service and the declarative game service client — assembles cleanly.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "eureka.client.enabled=false",
      "platform.app.jwtSecret=test-only-jwt-secret-0123456789abcdef0123456789abcdef"
    })
class DotsAndBoxesMultiplayerApplicationTest {

  @Autowired private MultiplayerDotsAndBoxesService multiplayerDotsAndBoxesService;

  @Autowired private DotsAndBoxesGameServiceClient dotsAndBoxesGameServiceClient;

  @Test
  void testApplicationContextAssemblesTheMultiplayerWiring() {

    assertThat(multiplayerDotsAndBoxesService).isNotNull();
    assertThat(dotsAndBoxesGameServiceClient).isNotNull();
  }
}
