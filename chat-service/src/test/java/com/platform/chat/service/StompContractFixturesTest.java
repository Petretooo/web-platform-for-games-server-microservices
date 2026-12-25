package com.platform.chat.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.chat.dto.Message;
import com.platform.chat.dto.MessageDiscussion;
import com.platform.chat.util.GameRoomStatus;
import com.platform.chat.web.ChatController;
import com.platform.common.stomp.StompProtocol;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * RT-01 contract fixtures: the shared {@code docs/stomp-contract/fixtures.json} must describe
 * the chat service's live destinations and payload shapes. The fixtures are the single source of
 * truth the frontend tests validate against too, so a drift on either side fails here.
 */
class StompContractFixturesTest {

  private static final String SERVICE = "chat";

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
    assertThat(fixtures.at("/limits/chatMaxMessageLength").asInt())
        .isEqualTo(ChatServiceImpl.MAX_MESSAGE_LENGTH);
    assertThat(fixtures.at("/limits/chatJoinHistorySize").asInt())
        .isEqualTo(ChatServiceImpl.JOIN_HISTORY_SIZE);
    assertThat(fixtures.at("/limits/chatMaxPageSize").asInt())
        .isEqualTo(ChatServiceImpl.MAX_PAGE_SIZE);
    assertThat(fixtures.at("/statuses/room").toString())
        .isEqualTo("[\"JOIN\",\"MESSAGE\",\"LEAVE\"]");
  }

  @Test
  void testDestinationsMatchControllerConstants() throws Exception {
    // The controller constant omits the /app prefix the broker strips before dispatch.
    assertThat("/app" + controllerConstant("MESSAGE_DESTINATION"))
        .isEqualTo(fixtures.at("/services/" + SERVICE + "/sendDestinations/0").asText());
    assertThat(controllerConstant("CHATROOM_DESTINATION"))
        .isEqualTo(fixtures.at("/services/" + SERVICE + "/subscribeDestinations/0").asText());
  }

  @Test
  void testInboundFixturesDeserializeIntoDtos() throws Exception {
    Message message =
        objectMapper.treeToValue(
            fixtures.at("/services/" + SERVICE + "/inbound/message"), Message.class);
    assertThat(message.getSenderName()).isEqualTo("alice");
    assertThat(message.getMessage()).isEqualTo("hello");
    assertThat(message.getStatus()).isEqualTo(GameRoomStatus.MESSAGE);
  }

  @Test
  void testBroadcastFixturesDeserializeIntoDtos() throws Exception {
    MessageDiscussion discussion =
        objectMapper.treeToValue(
            fixtures.at("/services/" + SERVICE + "/broadcast/discussion"), MessageDiscussion.class);
    assertThat(discussion.getStatus()).isEqualTo(GameRoomStatus.MESSAGE);
    assertThat(discussion.getMessages()).hasSize(1);
    assertThat(discussion.getMessages().getFirst().getId()).isEqualTo("msg-1");
  }

  @Test
  void testUnknownFieldsAreIgnoredSafely() throws Exception {
    // RT-01: a future envelope field (version/sequence/actor) must not break deserialization.
    JsonNode message =
        objectMapper.readTree(
            "{\"senderName\":\"alice\",\"message\":\"hello\",\"status\":\"MESSAGE\","
                + "\"version\":1,\"sequence\":7,\"actor\":\"alice\",\"futureField\":true}");
    Message parsed = objectMapper.treeToValue(message, Message.class);
    assertThat(parsed.getSenderName()).isEqualTo("alice");
    assertThat(parsed.getStatus()).isEqualTo(GameRoomStatus.MESSAGE);
  }

  @Test
  void testUnknownStatusIsRejectedSafely() {
    // An unknown status fails deserialization before any handler runs: the sender gets a
    // STOMP ERROR frame and nothing is broadcast.
    assertThatThrownBy(() ->
            objectMapper.readValue(
                "{\"senderName\":\"alice\",\"message\":\"hello\",\"status\":\"TELEPORT\"}",
                Message.class))
        .isInstanceOf(JsonMappingException.class);
  }

  private static String controllerConstant(String name) throws Exception {
    Field field = ChatController.class.getDeclaredField(name);
    field.setAccessible(true);
    return (String) field.get(null);
  }
}
