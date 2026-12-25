package com.platform.dotsandboxes.multiplayer.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.common.stomp.StompProtocol;
import com.platform.dotsandboxes.multiplayer.util.GameRoomStatus;
import com.platform.dotsandboxes.multiplayer.web.MultiplayerDotsAndBoxesController;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.SendTo;

/**
 * RT-01 contract fixtures: the shared {@code docs/stomp-contract/fixtures.json} must describe
 * this service's live destinations and payload shapes. The fixtures are the single source of
 * truth the frontend tests validate against too, so a drift on either side fails here.
 */
class StompContractFixturesTest {

  private static final String SERVICE = "dotsandboxes";

  private static final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

  private static JsonNode fixtures;

  @BeforeAll
  static void loadFixtures() throws IOException {
    Path fixturesPath =
        Path.of("..", "docs", "stomp-contract", "fixtures.json").toAbsolutePath().normalize();
    fixtures = objectMapper.readTree(Files.readString(fixturesPath));
  }

  @Test
  void testProtocolVersionAndLimitsMatchStompProtocol() {
    assertThat(fixtures.get("protocolVersion").asInt()).isEqualTo(StompProtocol.VERSION);
    assertThat(fixtures.at("/limits/maxSendPayloadBytes").asInt())
        .isEqualTo(StompProtocol.MAX_SEND_PAYLOAD_BYTES);
    assertThat(fixtures.at("/statuses/room").toString())
        .isEqualTo("[\"JOIN\",\"MESSAGE\",\"LEAVE\"]");
    assertThat(fixtures.at("/statuses/lobby").toString()).isEqualTo("[\"JOIN\",\"READY\"]");
  }

  @Test
  void testDestinationsMatchControllerAnnotations() {
    List<String> sendDestinations = new ArrayList<>();
    List<String> subscribeDestinations = new ArrayList<>();
    for (var method : MultiplayerDotsAndBoxesController.class.getDeclaredMethods()) {
      MessageMapping mapping = method.getAnnotation(MessageMapping.class);
      SendTo sendTo = method.getAnnotation(SendTo.class);
      if (mapping != null) {
        sendDestinations.add("/app" + mapping.value()[0]);
      }
      if (sendTo != null) {
        subscribeDestinations.add(sendTo.value()[0]);
      }
    }
    assertThat(sendDestinations)
        .containsExactlyInAnyOrderElementsOf(destinations("sendDestinations"));
    assertThat(subscribeDestinations)
        .containsExactlyInAnyOrderElementsOf(destinations("subscribeDestinations"));
  }

  @Test
  void testInboundFixturesDeserializeIntoDtos() throws Exception {
    JsonNode inbound = fixtures.at("/services/" + SERVICE + "/inbound");

    DotsAndBoxesDto tryDto =
        objectMapper.treeToValue(inbound.get("gameTry"), DotsAndBoxesDto.class);
    assertThat(tryDto.getSenderId()).isEqualTo("user-1");
    assertThat(tryDto.getMessage()).isEqualTo("a1-b1");
    assertThat(tryDto.getStatus()).isEqualTo(GameRoomStatus.MESSAGE);

    LobbyDto lobby = objectMapper.treeToValue(inbound.get("lobby"), LobbyDto.class);
    assertThat(lobby.getSenderUsername()).isEqualTo("alice");
    assertThat(lobby.getSenderStatus()).isEqualTo("JOIN");
  }

  @Test
  void testBroadcastFixturesDeserializeIntoDtos() throws Exception {
    JsonNode broadcast = fixtures.at("/services/" + SERVICE + "/broadcast");

    DotsAndBoxesResultDto result =
        objectMapper.treeToValue(broadcast.get("gameResult"), DotsAndBoxesResultDto.class);
    assertThat(result.getSenderId()).isEqualTo("user-1");
    assertThat(result.isTryAgain()).isTrue();
    assertThat(result.getGameDetails()).isNotNull();
    assertThat(result.getGameDetails().getGameSize()).isEqualTo(3);
    assertThat(result.getGameDetails().getBoxDetails()).hasSize(1);
    assertThat(result.getGameDetails().getEdges()).hasSize(1);
    assertThat(result.getGameDetails().getEdges().getFirst().getFromDot()).isEqualTo("a1");

    LobbyDto lobby = objectMapper.treeToValue(broadcast.get("lobby"), LobbyDto.class);
    assertThat(lobby.getSecondUserStatus()).isEqualTo("READY");
  }

  @Test
  void testUnknownFieldsAreIgnoredSafely() throws Exception {
    // RT-01: a future envelope field (version/sequence/actor) must not break deserialization.
    JsonNode gameTry =
        objectMapper.readTree(
            "{\"senderId\":\"user-1\",\"message\":\"a1-b1\",\"status\":\"MESSAGE\","
                + "\"version\":1,\"sequence\":7,\"actor\":\"alice\",\"futureField\":true}");
    DotsAndBoxesDto tryDto = objectMapper.treeToValue(gameTry, DotsAndBoxesDto.class);
    assertThat(tryDto.getSenderId()).isEqualTo("user-1");
    assertThat(tryDto.getStatus()).isEqualTo(GameRoomStatus.MESSAGE);
  }

  @Test
  void testUnknownStatusIsRejectedSafely() {
    // An unknown status fails deserialization before any handler runs: the sender gets a
    // STOMP ERROR frame and nothing is broadcast.
    assertThatThrownBy(() ->
            objectMapper.readValue(
                "{\"senderId\":\"user-1\",\"message\":\"a1-b1\",\"status\":\"TELEPORT\"}",
                DotsAndBoxesDto.class))
        .isInstanceOf(JsonMappingException.class);
  }

  private List<String> destinations(String key) {
    return StreamSupport.stream(
            Spliterators.spliteratorUnknownSize(
                fixtures.at("/services/" + SERVICE + "/" + key).elements(), Spliterator.ORDERED),
            false)
        .map(JsonNode::asText)
        .toList();
  }
}
