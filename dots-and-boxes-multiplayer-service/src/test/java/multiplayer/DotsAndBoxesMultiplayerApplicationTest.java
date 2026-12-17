package multiplayer;

import static org.assertj.core.api.Assertions.assertThat;

import multiplayer.service.MultiplayerDotsAndBoxesService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.client.RestTemplate;

/**
 * Boots the production dots-and-boxes multiplayer application on a random port with Eureka
 * disabled to prove the real configuration — STOMP WebSocket wiring guarded by the shared JWT
 * handshake interceptor, the multiplayer service and the REST template — assembles cleanly.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "eureka.client.enabled=false")
class DotsAndBoxesMultiplayerApplicationTest {

  @Autowired private MultiplayerDotsAndBoxesService multiplayerDotsAndBoxesService;

  @Autowired private RestTemplate restTemplate;

  @Test
  void testApplicationContextAssemblesTheMultiplayerWiring() {

    assertThat(multiplayerDotsAndBoxesService).isNotNull();
    assertThat(restTemplate).isNotNull();
  }
}
