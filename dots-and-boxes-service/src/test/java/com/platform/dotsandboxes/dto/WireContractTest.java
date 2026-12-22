package com.platform.dotsandboxes.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.dotsandboxes.model.Game;
import com.platform.dotsandboxes.model.GameRoom;
import com.platform.dotsandboxes.util.GameMode;
import com.platform.dotsandboxes.util.GameRoomStatus;
import com.platform.dotsandboxes.util.GameTitle;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Wire-contract tests: every DTO and the room model round-trip through real Jackson serialization
 * so the REST payloads keep their exact shape. The result DTO's {@code isDraw} field serializes
 * under the {@code draw} key, and the room model hides its game — both contracts must not change.
 * The game model hides its Neo4j graph fields (boxes and membership) the same way.
 */
class WireContractTest {

  private static final String SENDER_ID = "sender-1";

  private static final String WINNER_ID = "winner-1";

  private static final String LOSER_ID = "loser-1";

  private static final String USER_ID = "user-1";

  private static final String USERNAME = "Peter";

  private static final String EMAIL = "peter@example.com";

  private static final String PASSWORD = "secret";

  private static final String ENDPOINT = "/api/v1/dots-and-boxes/rooms/create";

  private static final String STATUS = "SUCCESS";

  private static final String GAME_TITLE = "DOTSANDBOXES";

  private static final String ROOM_ID = "room-1";

  private static final String ROOM_NAME = "room-name";

  private static final String GAME_ID = "game-1";

  private static final String SYMBOL_X = "X";

  private static final String SYMBOL_O = "O";

  private static final String TURN_USER_ID = "turn-user-1";

  private static final String FROM_DOT = "A1";

  private static final String TO_DOT = "B2";

  private static final String EDGE_COLOR = "red";

  private static final String BOX_COLOR = "#e74a4a6c";

  private static final String BOX_NAME = "A1-B2-C3-D4";

  private static final int GAME_SIZE = 7;

  private static final int ORDER_EDGE = 3;

  private static final int ORDER_BOX = 5;

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  void testResultDtoSerializesUnderItsWireKeys() throws Exception {

    GameDetailsDto gameDetails = new GameDetailsDto();
    gameDetails.setGameId(GAME_ID);

    DotsAndBoxesResultDto resultDto = new DotsAndBoxesResultDto();
    resultDto.setSenderId(SENDER_ID);
    resultDto.setWinnerId(WINNER_ID);
    resultDto.setLoserId(LOSER_ID);
    resultDto.setGameDetails(gameDetails);
    resultDto.setTryAgain(true);
    resultDto.setDraw(true);

    String json = objectMapper.writeValueAsString(resultDto);
    JsonNode node = objectMapper.readTree(json);

    assertThat(node.get("senderId").asText()).isEqualTo(SENDER_ID);
    assertThat(node.get("winnerId").asText()).isEqualTo(WINNER_ID);
    assertThat(node.get("loserId").asText()).isEqualTo(LOSER_ID);
    assertThat(node.get("gameDetails").get("gameId").asText()).isEqualTo(GAME_ID);
    assertThat(node.get("tryAgain").asBoolean()).isTrue();
    // The isDraw field travels under the "draw" wire key.
    assertThat(node.get("draw").asBoolean()).isTrue();
    assertThat(node.has("isDraw")).isFalse();

    DotsAndBoxesResultDto roundTrip = objectMapper.readValue(json, DotsAndBoxesResultDto.class);
    assertThat(roundTrip.isDraw()).isTrue();
    assertThat(roundTrip.getSenderId()).isEqualTo(SENDER_ID);
    assertThat(roundTrip.getGameDetails().getGameId()).isEqualTo(GAME_ID);
  }

  @Test
  void testGameDetailsDtoCarriesTheBoardState() throws Exception {

    EdgeDetailsDto edgeDetailsDto = new EdgeDetailsDto();
    edgeDetailsDto.setFromDot(FROM_DOT);
    edgeDetailsDto.setToDot(TO_DOT);
    edgeDetailsDto.setEdgeAvailable(false);
    edgeDetailsDto.setEdgeColor(EDGE_COLOR);
    edgeDetailsDto.setUserId(USER_ID);
    edgeDetailsDto.setOrderEdge(ORDER_EDGE);

    BoxDetailsDto boxDetailsDto = new BoxDetailsDto();
    boxDetailsDto.setBoxName(BOX_NAME);
    boxDetailsDto.setBoxAvailable(false);
    boxDetailsDto.setBoxColor(BOX_COLOR);
    boxDetailsDto.setUserId(USER_ID);
    boxDetailsDto.setOrderBox(ORDER_BOX);

    GameDetailsDto gameDetailsDto = new GameDetailsDto();
    gameDetailsDto.setGameId(GAME_ID);
    gameDetailsDto.setWinnerUsername(USERNAME);
    gameDetailsDto.setBoxDetails(List.of(boxDetailsDto));
    gameDetailsDto.setEdges(List.of(edgeDetailsDto));
    gameDetailsDto.setGameSize(GAME_SIZE);

    String json = objectMapper.writeValueAsString(gameDetailsDto);
    JsonNode node = objectMapper.readTree(json);

    assertThat(node.get("gameId").asText()).isEqualTo(GAME_ID);
    assertThat(node.get("winnerUsername").asText()).isEqualTo(USERNAME);
    assertThat(node.get("gameSize").asInt()).isEqualTo(GAME_SIZE);

    JsonNode edge = node.get("edges").get(0);
    assertThat(edge.get("fromDot").asText()).isEqualTo(FROM_DOT);
    assertThat(edge.get("toDot").asText()).isEqualTo(TO_DOT);
    // The isEdgeAvailable field travels under the "edgeAvailable" wire key.
    assertThat(edge.get("edgeAvailable").asBoolean()).isFalse();
    assertThat(edge.get("edgeColor").asText()).isEqualTo(EDGE_COLOR);
    assertThat(edge.get("orderEdge").asInt()).isEqualTo(ORDER_EDGE);

    JsonNode box = node.get("boxDetails").get(0);
    assertThat(box.get("boxName").asText()).isEqualTo(BOX_NAME);
    // The isBoxAvailable field travels under the "boxAvailable" wire key.
    assertThat(box.get("boxAvailable").asBoolean()).isFalse();
    assertThat(box.get("boxColor").asText()).isEqualTo(BOX_COLOR);
    assertThat(box.get("orderBox").asInt()).isEqualTo(ORDER_BOX);
  }

  @Test
  void testUserDeserializesFromItsFourKeyCreator() throws Exception {

    String json =
        """
        {"userId":"%s","username":"%s","email":"%s","password":"%s"}
        """
            .formatted(USER_ID, USERNAME, EMAIL, PASSWORD);

    User user = objectMapper.readValue(json, User.class);

    assertThat(user.getUserId()).isEqualTo(USER_ID);
    assertThat(user.getUsername()).isEqualTo(USERNAME);
    assertThat(user.getEmail()).isEqualTo(EMAIL);
    assertThat(user.getPassword()).isEqualTo(PASSWORD);
  }

  @Test
  void testThreeArgUserConstructorLeavesTheUserIdEmpty() {

    User user = new User(USERNAME, EMAIL, PASSWORD);

    assertThat(user.getUserId()).isNull();
    assertThat(user.getUsername()).isEqualTo(USERNAME);
    assertThat(user.getEmail()).isEqualTo(EMAIL);
    assertThat(user.getPassword()).isEqualTo(PASSWORD);
  }

  @Test
  void testGameRecordRoundTripsWithItsEnumNames() throws Exception {

    GameRecord record =
        new GameRecord(GameTitle.DOTSANDBOXES, GameMode.MULTIPLAYER, null, ENDPOINT, STATUS);

    String json = objectMapper.writeValueAsString(record);
    JsonNode node = objectMapper.readTree(json);

    assertThat(node.get("gameTitle").asText()).isEqualTo(GAME_TITLE);
    assertThat(node.get("gameMode").asText()).isEqualTo(GameMode.MULTIPLAYER.name());
    assertThat(node.get("userId").isNull()).isTrue();
    assertThat(node.get("endpoint").asText()).isEqualTo(ENDPOINT);
    assertThat(node.get("status").asText()).isEqualTo(STATUS);

    GameRecord roundTrip = objectMapper.readValue(json, GameRecord.class);
    assertThat(roundTrip).isEqualTo(record);
  }

  @Test
  void testTryDtoCarriesTheRoomAndTheMessage() throws Exception {

    DotsAndBoxesDto message = new DotsAndBoxesDto();
    message.setSenderId(SENDER_ID);
    message.setMessage("A1-B2");
    message.setStatus(GameRoomStatus.MESSAGE);
    DotsAndBoxesTryDto tryDto = new DotsAndBoxesTryDto();
    tryDto.setRoom(new GameRoom());
    tryDto.setMessage(message);

    String json = objectMapper.writeValueAsString(tryDto);
    JsonNode node = objectMapper.readTree(json);

    assertThat(node.has("room")).isTrue();
    assertThat(node.get("message").get("senderId").asText()).isEqualTo(SENDER_ID);
    assertThat(node.get("message").get("message").asText()).isEqualTo("A1-B2");
    assertThat(node.get("message").get("status").asText()).isEqualTo(GameRoomStatus.MESSAGE.name());
  }

  @Test
  void testRoomCreationDtoCarriesTheRoomName() throws Exception {

    GameRoomDotsAndBoxesDto dto = new GameRoomDotsAndBoxesDto();
    dto.setGameRoomName(ROOM_NAME);
    dto.setFirstUserId(USER_ID);

    String json = objectMapper.writeValueAsString(dto);
    JsonNode node = objectMapper.readTree(json);

    assertThat(node.get("gameRoomName").asText()).isEqualTo(ROOM_NAME);
    assertThat(node.get("firstUserId").asText()).isEqualTo(USER_ID);
  }

  @Test
  void testPlayerDtoCarriesTheRoomAndThePlayer() throws Exception {

    DotsAndBoxesPlayerDto playerDto = new DotsAndBoxesPlayerDto();
    playerDto.setGameRoomId(ROOM_ID);
    playerDto.setUserId(USER_ID);

    String json = objectMapper.writeValueAsString(playerDto);
    JsonNode node = objectMapper.readTree(json);

    assertThat(node.get("gameRoomId").asText()).isEqualTo(ROOM_ID);
    assertThat(node.get("userId").asText()).isEqualTo(USER_ID);
  }

  @Test
  void testRoomHidesItsGameAndCarriesItsWireFields() throws Exception {

    Game game = new Game();
    game.setId(GAME_ID);
    GameRoom room = new GameRoom();
    room.setGameRoomId(ROOM_ID);
    room.setGameRoomName(ROOM_NAME);
    room.setGameTitle(GAME_TITLE);
    room.setActive(true);
    room.setGame(game);
    room.setFirstUser(USER_ID);
    room.setFirstUserSymbol(SYMBOL_X);
    room.setSecondUser("second-user");
    room.setSecondUserSymbol(SYMBOL_O);
    room.setCurrentTurnUserId(TURN_USER_ID);

    String json = objectMapper.writeValueAsString(room);
    JsonNode node = objectMapper.readTree(json);

    // The room hides its game: the relay could not round-trip it anyway.
    assertThat(node.has("game")).isFalse();
    assertThat(node.get("gameRoomId").asText()).isEqualTo(ROOM_ID);
    assertThat(node.get("gameRoomName").asText()).isEqualTo(ROOM_NAME);
    assertThat(node.get("gameTitle").asText()).isEqualTo(GAME_TITLE);
    assertThat(node.get("active").asBoolean()).isTrue();
    assertThat(node.get("firstUser").asText()).isEqualTo(USER_ID);
    assertThat(node.get("firstUserSymbol").asText()).isEqualTo(SYMBOL_X);
    assertThat(node.get("secondUserSymbol").asText()).isEqualTo(SYMBOL_O);
    assertThat(node.get("currentTurnUserId").asText()).isEqualTo(TURN_USER_ID);
  }

  @Test
  void testGameCarriesItsWinnerAndHidesItsGraphFields() throws Exception {

    Game game = new Game();
    game.setId(GAME_ID);
    game.setWinnerUsername(USERNAME);

    String json = objectMapper.writeValueAsString(game);
    JsonNode node = objectMapper.readTree(json);

    // The board boxes and the membership never travel to the clients.
    assertThat(node.has("boxes")).isFalse();
    assertThat(node.has("players")).isFalse();
    assertThat(node.has("users")).isFalse();
    assertThat(node.get("id").asText()).isEqualTo(GAME_ID);
    assertThat(node.get("winnerUsername").asText()).isEqualTo(USERNAME);
  }
}
