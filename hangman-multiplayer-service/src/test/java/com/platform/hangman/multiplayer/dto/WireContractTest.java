package com.platform.hangman.multiplayer.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.hangman.multiplayer.model.HangmanGame;
import com.platform.hangman.multiplayer.model.HangmanGameStats;
import com.platform.hangman.multiplayer.model.HangmanGameUser;
import com.platform.hangman.multiplayer.model.HangmanGameUserId;
import com.platform.hangman.multiplayer.model.Symbol;
import com.platform.hangman.multiplayer.util.GameRoomStatus;
import com.platform.hangman.multiplayer.util.GameStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Wire-contract tests: every model and DTO round-trips through real Jackson serialization so the
 * REST and STOMP payloads keep their exact shape. The hangman game service reports the symbol
 * set under the capitalized {@code Characters} key — a wire contract that must not change.
 */
class WireContractTest {

  private static final String GAME_ID = "game-1";

  private static final String USER_ID = "user-1";

  private static final String CHARACTER_ID = "char-1";

  private static final char LETTER_A = 'a';

  private static final int NUMBER_TRIES = 3;

  private static final int WRONG_TRIES = 2;

  private static final String ROOM_ID = "room-1";

  private static final String ROOM_NAME = "hangman room";

  private static final String GAME_TITLE = "Hangman";

  private static final String WORD = "apple";

  private static final String SENDER_USERNAME = "alice";

  private static final String STATUS_JOIN = "JOIN";

  private static final String SEND_TO = "send-to";

  private static final String SEND_FROM = "send-from";

  private static final String GAME_RESULT = "won";

  private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

  @Test
  void testGameRoomResultsDtoUsesTheDrawWireKey() throws Exception {

    GameRoomResultsDto resultsDto = new GameRoomResultsDto();
    resultsDto.setUserOutOfTriesId(USER_ID);
    resultsDto.setWinnerId(SEND_TO);
    resultsDto.setLoserId(SEND_FROM);
    resultsDto.setDraw(true);

    String json = objectMapper.writeValueAsString(resultsDto);

    assertThat(json).contains("\"draw\":true");
    assertThat(json).doesNotContain("isDraw");
    GameRoomResultsDto parsed =
        objectMapper.readValue(
            "{\"userOutOfTriesId\":\"" + USER_ID + "\",\"draw\":true}", GameRoomResultsDto.class);
    assertThat(parsed.getUserOutOfTriesId()).isEqualTo(USER_ID);
    assertThat(parsed.isDraw()).isTrue();
  }

  @Test
  void testGameRoomTryDtoRoundTripsWithItsStatusEnum() throws Exception {

    GameRoomTryDto message = new GameRoomTryDto();
    message.setUserId(USER_ID);
    message.setSenderName(SENDER_USERNAME);
    message.setMessage(WORD);
    message.setDate("2026-12-18");
    message.setStatus(GameRoomStatus.MESSAGE);

    String json = objectMapper.writeValueAsString(message);
    GameRoomTryDto parsed = objectMapper.readValue(json, GameRoomTryDto.class);

    assertThat(parsed.getUserId()).isEqualTo(USER_ID);
    assertThat(parsed.getSenderName()).isEqualTo(SENDER_USERNAME);
    assertThat(parsed.getMessage()).isEqualTo(WORD);
    assertThat(parsed.getDate()).isEqualTo("2026-12-18");
    assertThat(parsed.getStatus()).isEqualTo(GameRoomStatus.MESSAGE);
  }

  @Test
  void testLobbyDtoRoundTrips() throws Exception {

    LobbyDto message = new LobbyDto();
    message.setSenderUsername(SENDER_USERNAME);
    message.setSenderStatus(STATUS_JOIN);
    message.setFirstUserUsername(SENDER_USERNAME);
    message.setSecondUserUsername("bob");
    message.setFirstUserStatus(STATUS_JOIN);
    message.setSecondUserStatus(STATUS_JOIN);

    String json = objectMapper.writeValueAsString(message);
    LobbyDto parsed = objectMapper.readValue(json, LobbyDto.class);

    assertThat(parsed.getSenderUsername()).isEqualTo(SENDER_USERNAME);
    assertThat(parsed.getSenderStatus()).isEqualTo(STATUS_JOIN);
    assertThat(parsed.getFirstUserUsername()).isEqualTo(SENDER_USERNAME);
    assertThat(parsed.getSecondUserUsername()).isEqualTo("bob");
  }

  @Test
  void testGameRoomInfoDtoDeserializesUnderItsCreatorKeys() throws Exception {

    String json =
        """
        {"gameRoomId":"room-1","gameRoomName":"hangman room","gameTitle":"Hangman",
         "word":"apple","winnerId":"winner-1","loserId":"loser-1","gameStatus":"WON",
         "firstUser":null,"secondUser":null}
        """;

    GameRoomInfoDto parsed = objectMapper.readValue(json, GameRoomInfoDto.class);

    assertThat(parsed.getGameRoomId()).isEqualTo(ROOM_ID);
    assertThat(parsed.getGameRoomName()).isEqualTo(ROOM_NAME);
    assertThat(parsed.getGameTitle()).isEqualTo(GAME_TITLE);
    assertThat(parsed.getWord()).isEqualTo(WORD);
    assertThat(parsed.getWinnerId()).isEqualTo("winner-1");
    assertThat(parsed.getLoserId()).isEqualTo("loser-1");
    assertThat(parsed.getGameStatus()).isEqualTo(GameStatus.WON);
  }

  @Test
  void testRoomUserDtoRoundTripsWithItsCharacterList() throws Exception {

    RoomUserDto roomUserDto = new RoomUserDto();
    roomUserDto.setUserId(USER_ID);
    roomUserDto.setUserTurn(true);
    roomUserDto.setUnusedCharacters(List.of(LETTER_A, 'b'));

    String json = objectMapper.writeValueAsString(roomUserDto);
    RoomUserDto parsed = objectMapper.readValue(json, RoomUserDto.class);

    assertThat(parsed.getUserId()).isEqualTo(USER_ID);
    assertThat(parsed.isUserTurn()).isTrue();
    assertThat(parsed.getUnusedCharacters()).containsExactly(LETTER_A, 'b');
  }

  @Test
  void testGameRoomDtoRoundTripsNested() throws Exception {

    GameRoomInfoDto room = new GameRoomInfoDto();
    room.setGameRoomId(ROOM_ID);
    GameRoomTryDto message = new GameRoomTryDto();
    message.setMessage(WORD);
    GameRoomDto gameRoomDto = new GameRoomDto();
    gameRoomDto.setGameRoomInfoDto(room);
    gameRoomDto.setGameRoomTryDto(message);

    String json = objectMapper.writeValueAsString(gameRoomDto);
    GameRoomDto parsed = objectMapper.readValue(json, GameRoomDto.class);

    assertThat(parsed.getGameRoomInfoDto().getGameRoomId()).isEqualTo(ROOM_ID);
    assertThat(parsed.getGameRoomTryDto().getMessage()).isEqualTo(WORD);
  }

  @Test
  void testHangmanGameDeserializesTheCapitalizedCharactersKey() throws Exception {

    String json =
        """
        {"id":"game-1","numberTries":3,"currentWord":"apple","hiddenWord":["a","p","p","l","e"],
         "Characters":[{"characterId":"char-1","letter":"a"}],"users":[],
         "gameStats":null}
        """;

    HangmanGame parsed = objectMapper.readValue(json, HangmanGame.class);

    assertThat(parsed.getId()).isEqualTo(GAME_ID);
    assertThat(parsed.getNumberTries()).isEqualTo(NUMBER_TRIES);
    assertThat(parsed.getCurrentWord()).isEqualTo(WORD);
    assertThat(parsed.getHiddenWord()).containsExactly('a', 'p', 'p', 'l', 'e');
    Set<Symbol> characters = parsed.getCharacters();
    assertThat(characters).hasSize(1);
    Symbol symbol = characters.iterator().next();
    assertThat(symbol.getCharacterId()).isEqualTo(CHARACTER_ID);
    assertThat(symbol.getLetter()).isEqualTo(LETTER_A);
  }

  @Test
  void testHangmanGameRoundTrips() throws Exception {

    HangmanGame hangmanGame = new HangmanGame();
    hangmanGame.setId(GAME_ID);
    hangmanGame.setNumberTries(NUMBER_TRIES);
    hangmanGame.setCurrentWord(WORD);
    hangmanGame.setHiddenWord(WORD.toCharArray());
    hangmanGame.setCharacters(Set.of(new Symbol(CHARACTER_ID, LETTER_A)));

    String json = objectMapper.writeValueAsString(hangmanGame);
    HangmanGame parsed = objectMapper.readValue(json, HangmanGame.class);

    assertThat(parsed.getId()).isEqualTo(GAME_ID);
    assertThat(parsed.getNumberTries()).isEqualTo(NUMBER_TRIES);
    assertThat(parsed.getCurrentWord()).isEqualTo(WORD);
    assertThat(parsed.getHiddenWord()).containsExactly('a', 'p', 'p', 'l', 'e');
  }

  @Test
  void testHangmanGameStatsRoundTripsWithLocalDateFields() throws Exception {

    HangmanGameStats stats = new HangmanGameStats();
    stats.setId(GAME_ID);
    stats.setWordFound(true);
    stats.setWrongTries(WRONG_TRIES);
    stats.setGameStart(LocalDate.of(2026, 12, 18));
    stats.setGameEnd(LocalDate.of(2026, 12, 19));
    stats.setGameResult(GAME_RESULT);
    stats.setGameId(GAME_ID);

    String json = objectMapper.writeValueAsString(stats);
    HangmanGameStats parsed = objectMapper.readValue(json, HangmanGameStats.class);

    assertThat(parsed.getId()).isEqualTo(GAME_ID);
    assertThat(parsed.isWordFound()).isTrue();
    assertThat(parsed.getWrongTries()).isEqualTo(WRONG_TRIES);
    assertThat(parsed.getGameStart()).isEqualTo(LocalDate.of(2026, 12, 18));
    assertThat(parsed.getGameEnd()).isEqualTo(LocalDate.of(2026, 12, 19));
    assertThat(parsed.getGameResult()).isEqualTo(GAME_RESULT);
    assertThat(parsed.getGameId()).isEqualTo(GAME_ID);
  }

  @Test
  void testHangmanGameUserIdRoundTrips() throws Exception {

    HangmanGameUserId hangmanGameUserId = new HangmanGameUserId(GAME_ID, USER_ID);

    String json = objectMapper.writeValueAsString(hangmanGameUserId);
    HangmanGameUserId parsed = objectMapper.readValue(json, HangmanGameUserId.class);

    assertThat(parsed.getGameId()).isEqualTo(GAME_ID);
    assertThat(parsed.getUserId()).isEqualTo(USER_ID);
  }

  @Test
  void testHangmanGameUserDeserializesUnderItsCreatorKey() throws Exception {

    String json = "{\"hangmanGameUserId\":{\"gameId\":\"game-1\",\"userId\":\"user-1\"}}";

    HangmanGameUser parsed = objectMapper.readValue(json, HangmanGameUser.class);

    assertThat(parsed.getHangmanGameUserId().getGameId()).isEqualTo(GAME_ID);
    assertThat(parsed.getHangmanGameUserId().getUserId()).isEqualTo(USER_ID);
  }

  @Test
  void testSymbolRoundTrips() throws Exception {

    Symbol symbol = new Symbol(CHARACTER_ID, LETTER_A);

    String json = objectMapper.writeValueAsString(symbol);
    Symbol parsed = objectMapper.readValue(json, Symbol.class);

    assertThat(parsed.getCharacterId()).isEqualTo(CHARACTER_ID);
    assertThat(parsed.getLetter()).isEqualTo(LETTER_A);
  }
}
