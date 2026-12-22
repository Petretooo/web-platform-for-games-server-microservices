package com.platform.tictactoe.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.tictactoe.model.TicTacToeGame;
import com.platform.tictactoe.model.TicTacToeGameRoom;
import com.platform.tictactoe.util.GameMode;
import com.platform.tictactoe.util.GameRoomStatus;
import com.platform.tictactoe.util.GameTitle;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Wire-contract tests: every DTO and the room model round-trip through real Jackson serialization
 * so the REST payloads keep their exact shape. The result DTO's {@code isDraw} field serializes
 * under the {@code draw} key, and the room model hides its game — both contracts must not change.
 */
class WireContractTest {

  private static final String SENDER_ID = "sender-1";

  private static final String WINNER_ID = "winner-1";

  private static final String LOSER_ID = "loser-1";

  private static final String USER_ID = "user-1";

  private static final String USERNAME = "Peter";

  private static final String EMAIL = "peter@example.com";

  private static final String PASSWORD = "secret";

  private static final String ENDPOINT = "/api/v1/tictactoe/rooms/create";

  private static final String STATUS = "SUCCESS";

  private static final String ROOM_ID = "room-1";

  private static final String ROOM_NAME = "room-name";

  private static final String GAME_TITLE = "TICTACTOE";

  private static final String SYMBOL_X = "X";

  private static final String SYMBOL_O = "O";

  private static final String SQUARE_MARK = "X";

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  void testResultDtoSerializesUnderItsWireKeys() throws Exception {

    TicTacToeResultDto resultDto = new TicTacToeResultDto();
    resultDto.setSenderId(SENDER_ID);
    resultDto.setWinnerId(WINNER_ID);
    resultDto.setLoserId(LOSER_ID);
    resultDto.setSquares(List.of(SQUARE_MARK));
    resultDto.setTryAgain(true);
    resultDto.setDraw(true);

    String json = objectMapper.writeValueAsString(resultDto);
    JsonNode node = objectMapper.readTree(json);

    assertThat(node.get("senderId").asText()).isEqualTo(SENDER_ID);
    assertThat(node.get("winnerId").asText()).isEqualTo(WINNER_ID);
    assertThat(node.get("loserId").asText()).isEqualTo(LOSER_ID);
    assertThat(node.get("squares").get(0).asText()).isEqualTo(SQUARE_MARK);
    assertThat(node.get("tryAgain").asBoolean()).isTrue();
    // The isDraw field travels under the "draw" wire key.
    assertThat(node.get("draw").asBoolean()).isTrue();
    assertThat(node.has("isDraw")).isFalse();

    TicTacToeResultDto roundTrip = objectMapper.readValue(json, TicTacToeResultDto.class);
    assertThat(roundTrip.isDraw()).isTrue();
    assertThat(roundTrip.getSenderId()).isEqualTo(SENDER_ID);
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
        new GameRecord(GameTitle.TICTACTOE, GameMode.MULTIPLAYER, null, ENDPOINT, STATUS);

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

    TicTacToeDto message = new TicTacToeDto();
    message.setSenderId(SENDER_ID);
    message.setMessage("4");
    message.setStatus(GameRoomStatus.MESSAGE);
    TicTacToeTryDto tryDto = new TicTacToeTryDto();
    tryDto.setRoom(new TicTacToeGameRoom());
    tryDto.setMessage(message);

    String json = objectMapper.writeValueAsString(tryDto);
    JsonNode node = objectMapper.readTree(json);

    assertThat(node.has("room")).isTrue();
    assertThat(node.get("message").get("senderId").asText()).isEqualTo(SENDER_ID);
    assertThat(node.get("message").get("message").asText()).isEqualTo("4");
    assertThat(node.get("message").get("status").asText()).isEqualTo(GameRoomStatus.MESSAGE.name());
  }

  @Test
  void testRoomCreationDtoCarriesTheRoomName() throws Exception {

    GameRoomTicTacToeDto dto = new GameRoomTicTacToeDto();
    dto.setGameRoomName(ROOM_NAME);
    dto.setFirstUserId(USER_ID);

    String json = objectMapper.writeValueAsString(dto);
    JsonNode node = objectMapper.readTree(json);

    assertThat(node.get("gameRoomName").asText()).isEqualTo(ROOM_NAME);
    assertThat(node.get("firstUserId").asText()).isEqualTo(USER_ID);
  }

  @Test
  void testPlayerDtoCarriesTheRoomAndThePlayer() throws Exception {

    TicTacToePlayerDto playerDto = new TicTacToePlayerDto();
    playerDto.setGameRoomId(ROOM_ID);
    playerDto.setUserId(USER_ID);

    String json = objectMapper.writeValueAsString(playerDto);
    JsonNode node = objectMapper.readTree(json);

    assertThat(node.get("gameRoomId").asText()).isEqualTo(ROOM_ID);
    assertThat(node.get("userId").asText()).isEqualTo(USER_ID);
  }

  @Test
  void testRoomHidesItsGameAndCarriesItsWireFields() throws Exception {

    TicTacToeGame game = new TicTacToeGame();
    game.setId("game-1");
    TicTacToeGameRoom room = new TicTacToeGameRoom();
    room.setGameRoomId(ROOM_ID);
    room.setGameRoomName(ROOM_NAME);
    room.setGameTitle(GAME_TITLE);
    room.setActive(true);
    room.setGame(game);
    room.setFirstUser(USER_ID);
    room.setFirstUserSymbol(SYMBOL_X);
    room.setSecondUser("second-user");
    room.setSecondUserSymbol(SYMBOL_O);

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
  }

  @Test
  void testGameCarriesItsBoardAndHidesItsJoinRows() throws Exception {

    TicTacToeGame game = new TicTacToeGame();
    game.setId("game-1");
    game.setBoard("X.X......");

    String json = objectMapper.writeValueAsString(game);
    JsonNode node = objectMapper.readTree(json);

    // The join rows never travel to the clients.
    assertThat(node.has("users")).isFalse();
    assertThat(node.get("board").asText()).isEqualTo("X.X......");
  }

  @Test
  void testResultDtoSquaresUseNullForEmptySquares() throws Exception {

    TicTacToeResultDto resultDto = new TicTacToeResultDto();
    List<String> squares = new ArrayList<>();
    squares.add(SQUARE_MARK);
    squares.add(null);
    resultDto.setSquares(squares);

    String json = objectMapper.writeValueAsString(resultDto);
    JsonNode node = objectMapper.readTree(json);

    assertThat(node.get("squares").get(0).asText()).isEqualTo(SQUARE_MARK);
    assertThat(node.get("squares").get(1).isNull()).isTrue();
  }
}
