package com.platform.hangman.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameRoom;
import com.platform.hangman.model.Ranking;
import com.platform.hangman.util.GameMode;
import com.platform.hangman.util.GameRoomStatus;
import com.platform.hangman.util.GameStatus;
import com.platform.hangman.util.GameTitle;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Wire-contract tests: every DTO and the room model round-trip through real Jackson serialization
 * so the REST payloads keep their exact shape. The answer word of the game and the secret word of
 * the room info are {@code @JsonIgnore}-d (P0 fix, preserved), the result flag travels under the
 * {@code draw} key, the transient user fields never travel, and the five-key user creator is the
 * Jackson contract — all must not change.
 */
class WireContractTest {

  private static final String USER_ID = "user-id";

  private static final String USERNAME = "player";

  private static final String EMAIL = "player@example.com";

  private static final String PASSWORD = "password";

  private static final String OUT_OF_TRIES_USER_ID = "out-of-tries-user-id";

  private static final String WINNER_ID = "winner-id";

  private static final String LOSER_ID = "loser-id";

  private static final String GAME_ID = "game-id";

  private static final String ANSWER_WORD = "hangman";

  private static final String ROOM_ID = "room-id";

  private static final String ROOM_NAME = "room-name";

  private static final String GAME_TITLE_NAME = "HANGMAN";

  private static final String RANK_ID = "rank-id";

  private static final String ENDPOINT = "/api/v1/hangman/rooms/create";

  private static final String SUCCESS_STATUS = "SUCCESS";

  private static final String SENDER_ID = "sender-id";

  private static final String SENDER_NAME = "sender-name";

  private static final String MESSAGE = "message";

  private static final String DATE_VALUE = "2026-12-18";

  private static final LocalDate RANK_DATE = LocalDate.parse(DATE_VALUE);

  private static final int RANK_SCORE = 500;

  private static final char[] HIDDEN_WORD = {'h', 'i', 'd', 'd', 'e', 'n'};

  private static final String HIDDEN_WORD_AS_STRING = "hidden";

  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    JavaTimeModule javaTimeModule = new JavaTimeModule();
    objectMapper.registerModule(javaTimeModule);
  }

  @Test
  void shouldDeserializeUserFromItsFiveKeyCreator() throws Exception {

    String json =
        """
        {"userId":"%s","username":"%s","email":"%s","password":"%s","rank":null}
        """
            .formatted(USER_ID, USERNAME, EMAIL, PASSWORD);

    User user = objectMapper.readValue(json, User.class);

    assertEquals(USER_ID, user.getUserId());
    assertEquals(USERNAME, user.getUsername());
    assertEquals(EMAIL, user.getEmail());
    assertEquals(PASSWORD, user.getPassword());
    assertNull(user.getRank());
  }

  @Test
  void shouldSerializeUserWithTheNullRanksKey() throws Exception {

    User user = new User(USERNAME, EMAIL, PASSWORD);
    user.setUserId(USER_ID);

    String json = objectMapper.writeValueAsString(user);
    JsonNode node = objectMapper.readTree(json);

    assertEquals(USER_ID, node.get("userId").asText());
    assertEquals(USERNAME, node.get("username").asText());
    assertEquals(EMAIL, node.get("email").asText());
    assertEquals(PASSWORD, node.get("password").asText());
    // The transient rank set travels as a null key when never populated (HEAD wire shape).
    assertTrue(node.has("rank"));
    assertTrue(node.get("rank").isNull());
  }

  @Test
  void shouldLeaveTheUserIdEmptyInThreeArgUser() {

    User user = new User(USERNAME, EMAIL, PASSWORD);

    assertNull(user.getUserId());
    assertNull(user.getRank());
    assertEquals(USERNAME, user.getUsername());
    assertEquals(EMAIL, user.getEmail());
    assertEquals(PASSWORD, user.getPassword());
  }

  @Test
  void shouldSerializeDrawResultUnderTheDrawKey() throws Exception {

    GameRoomResultDto resultDto = new GameRoomResultDto(true);

    String json = objectMapper.writeValueAsString(resultDto);
    JsonNode node = objectMapper.readTree(json);

    // The isDraw flag travels under the "draw" wire key.
    assertTrue(node.get("draw").asBoolean());
    assertFalse(node.has("isDraw"));

    GameRoomResultDto roundTrip = objectMapper.readValue(json, GameRoomResultDto.class);
    assertTrue(roundTrip.isDraw());
  }

  @Test
  void shouldCarryEveryResultShape() throws Exception {

    GameRoomResultDto outOfTries = new GameRoomResultDto(OUT_OF_TRIES_USER_ID);
    GameRoomResultDto winnerLoser = new GameRoomResultDto(WINNER_ID, LOSER_ID);

    JsonNode outOfTriesNode = objectMapper.readTree(objectMapper.writeValueAsString(outOfTries));
    assertEquals(OUT_OF_TRIES_USER_ID, outOfTriesNode.get("userOutOfTriesId").asText());
    assertFalse(outOfTriesNode.get("draw").asBoolean());

    JsonNode winnerLoserNode = objectMapper.readTree(objectMapper.writeValueAsString(winnerLoser));
    assertEquals(WINNER_ID, winnerLoserNode.get("winnerId").asText());
    assertEquals(LOSER_ID, winnerLoserNode.get("loserId").asText());
    assertFalse(winnerLoserNode.get("draw").asBoolean());
  }

  @Test
  void shouldHideTheAnswerWordOnTheGame() throws Exception {

    HangmanGame game = new HangmanGame();
    game.setId(GAME_ID);
    game.setCurrentWord(ANSWER_WORD);
    game.setHiddenWord(HIDDEN_WORD);

    String json = objectMapper.writeValueAsString(game);
    JsonNode node = objectMapper.readTree(json);

    // The secret answer word never travels to the clients (P0 fix, preserved).
    assertFalse(node.has("currentWord"));
    assertEquals(GAME_ID, node.get("id").asText());
    // The char[] masked word travels as a plain JSON string (Jackson behavior).
    assertEquals(HIDDEN_WORD_AS_STRING, node.get("hiddenWord").asText());
  }

  @Test
  void shouldHideTheSecretWordOnTheRoomInfoDto() throws Exception {

    GameRoomInfoDto infoDto = new GameRoomInfoDto();
    infoDto.setGameRoomId(ROOM_ID);
    infoDto.setGameRoomName(ROOM_NAME);
    infoDto.setWord(ANSWER_WORD);
    infoDto.setGameStatus(GameStatus.WON);

    String json = objectMapper.writeValueAsString(infoDto);
    JsonNode node = objectMapper.readTree(json);

    // The room's secret word never travels to the clients (P0 fix, preserved).
    assertFalse(node.has("word"));
    assertEquals(ROOM_ID, node.get("gameRoomId").asText());
    assertEquals(ROOM_NAME, node.get("gameRoomName").asText());
    assertEquals(GameStatus.WON.name(), node.get("gameStatus").asText());
  }

  @Test
  void shouldCarryTheRoomWireFieldsAndHideThePlayers() throws Exception {

    HangmanGameRoom room = new HangmanGameRoom();
    room.setGameRoomId(ROOM_ID);
    room.setGameRoomName(ROOM_NAME);
    room.setGameTitle(GAME_TITLE_NAME);
    room.setActive(true);
    room.setWord(ANSWER_WORD);
    room.setFirstUserId(USER_ID);
    room.setSecondUserId(LOSER_ID);

    String json = objectMapper.writeValueAsString(room);
    JsonNode node = objectMapper.readTree(json);

    assertEquals(ROOM_ID, node.get("gameRoomId").asText());
    assertEquals(ROOM_NAME, node.get("gameRoomName").asText());
    assertEquals(GAME_TITLE_NAME, node.get("gameTitle").asText());
    assertTrue(node.get("active").asBoolean());
    // The persisted room model keeps the word on the wire; only the players are hidden.
    assertEquals(ANSWER_WORD, node.get("word").asText());
    // The player ids never travel (@JsonIgnore); the transient player keys resolve to null.
    assertFalse(node.has("firstUserId"));
    assertFalse(node.has("secondUserId"));
    assertTrue(node.get("firstUser").isNull());
    assertTrue(node.get("secondUser").isNull());
  }

  @Test
  void shouldBuildTheRankingRowFromTheRanking() throws Exception {

    User user = new User(USERNAME, EMAIL, PASSWORD);
    Ranking ranking = new Ranking();
    ranking.setId(RANK_ID);
    ranking.setIdUserRank(USER_ID);
    ranking.setScore(RANK_SCORE);
    ranking.setWord(ANSWER_WORD);
    ranking.setDate(RANK_DATE);
    ranking.setUser(user);

    RankingDto dto = RankingDto.fromRanking(ranking);

    assertEquals(RANK_ID, dto.id());
    assertEquals(USER_ID, dto.idUserRank());
    assertEquals(USERNAME, dto.username());
    assertEquals(RANK_SCORE, dto.score());
    assertEquals(ANSWER_WORD, dto.word());
    assertEquals(RANK_DATE, dto.date());

    String json = objectMapper.writeValueAsString(dto);
    JsonNode node = objectMapper.readTree(json);

    // The full user object never travels; only its username does.
    assertFalse(node.has("user"));
    assertEquals(USERNAME, node.get("username").asText());
  }

  @Test
  void shouldRoundTripGameRecordWithItsEnumNames() throws Exception {

    GameRecord record =
        new GameRecord(GameTitle.HANGMAN, GameMode.MULTIPLAYER, null, ENDPOINT, SUCCESS_STATUS);

    String json = objectMapper.writeValueAsString(record);
    JsonNode node = objectMapper.readTree(json);

    assertEquals(GAME_TITLE_NAME, node.get("gameTitle").asText());
    assertEquals(GameMode.MULTIPLAYER.name(), node.get("gameMode").asText());
    assertTrue(node.get("userId").isNull());
    assertEquals(ENDPOINT, node.get("endpoint").asText());
    assertEquals(SUCCESS_STATUS, node.get("status").asText());

    GameRecord roundTrip = objectMapper.readValue(json, GameRecord.class);
    assertEquals(record, roundTrip);
  }

  @Test
  void shouldCarryTheTryDtoWireFields() throws Exception {

    GameRoomTryDto tryDto =
        new GameRoomTryDto(
            SENDER_ID, SENDER_NAME, MESSAGE, DATE_VALUE, GameRoomStatus.MESSAGE, null, null);

    String json = objectMapper.writeValueAsString(tryDto);
    JsonNode node = objectMapper.readTree(json);

    assertEquals(SENDER_ID, node.get("userId").asText());
    assertEquals(SENDER_NAME, node.get("senderName").asText());
    assertEquals(MESSAGE, node.get("message").asText());
    assertEquals(DATE_VALUE, node.get("date").asText());
    assertEquals(GameRoomStatus.MESSAGE.name(), node.get("status").asText());
  }
}
