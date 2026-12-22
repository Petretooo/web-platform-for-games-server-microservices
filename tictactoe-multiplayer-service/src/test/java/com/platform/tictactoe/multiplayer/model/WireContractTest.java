package com.platform.tictactoe.multiplayer.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Wire-contract tests for the room models: the JSON the tictactoe game service sends must
 * deserialize into the room, its game and its composite game-user id exactly as the multiplayer
 * service reads them, and the models serialize back with the same field names.
 */
class WireContractTest {

  private static final String GAME_ROOM_ID = "room-1";

  private static final String GAME_ROOM_NAME = "Alice vs Bob";

  private static final String GAME_TITLE = "Tic Tac Toe";

  private static final String GAME_ID = "game-1";

  private static final String WINNER_USERNAME = "alice";

  private static final String USER_ID = "alice";

  private static final String FIRST_USER_SYMBOL = "X";

  private static final String SECOND_USER_SYMBOL = "O";

  private static final String SECOND_USER_ID = "bob";

  private static final String ROOM_JSON =
      """
      {
        "gameRoomId": "room-1",
        "gameRoomName": "Alice vs Bob",
        "gameTitle": "Tic Tac Toe",
        "active": true,
        "game": {
          "id": "game-1",
          "winnerUsername": "alice"
        },
        "firstUser": "alice",
        "firstUserSymbol": "X",
        "secondUser": "bob",
        "secondUserSymbol": "O"
      }
      """;

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  void testTheRoomJsonDeserializesIntoTheRoomModel() throws Exception {

    TicTacToeGameRoom room = objectMapper.readValue(ROOM_JSON, TicTacToeGameRoom.class);

    String gameRoomId = room.getGameRoomId();
    assertThat(gameRoomId).isEqualTo(GAME_ROOM_ID);
    String gameRoomName = room.getGameRoomName();
    assertThat(gameRoomName).isEqualTo(GAME_ROOM_NAME);
    String gameTitle = room.getGameTitle();
    assertThat(gameTitle).isEqualTo(GAME_TITLE);
    boolean active = room.isActive();
    assertThat(active).isTrue();
    String firstUserSymbol = room.getFirstUserSymbol();
    assertThat(firstUserSymbol).isEqualTo(FIRST_USER_SYMBOL);
    String secondUserSymbol = room.getSecondUserSymbol();
    assertThat(secondUserSymbol).isEqualTo(SECOND_USER_SYMBOL);

    TicTacToeGame game = room.getGame();
    assertThat(game).isNotNull();
    String gameId = game.getId();
    assertThat(gameId).isEqualTo(GAME_ID);
    String winnerUsername = game.getWinnerUsername();
    assertThat(winnerUsername).isEqualTo(WINNER_USERNAME);
  }

  @Test
  void testTheRoomSerializesBackWithTheWireFieldNames() throws Exception {

    TicTacToeGameRoom room = objectMapper.readValue(ROOM_JSON, TicTacToeGameRoom.class);

    String roomJson = objectMapper.writeValueAsString(room);

    assertThat(roomJson).contains("\"gameRoomId\":\"room-1\"");
    assertThat(roomJson).contains("\"firstUserSymbol\":\"X\"");
    assertThat(roomJson).contains("\"secondUserSymbol\":\"O\"");
  }

  @Test
  void testTheGameUserCarriesItsCompositeId() throws Exception {

    TicTacToeGameUserId compositeId = new TicTacToeGameUserId(GAME_ID, USER_ID);
    TicTacToeGameUser gameUser = new TicTacToeGameUser(compositeId);

    TicTacToeGameUserId storedId = gameUser.getTictactoeGameUserId();
    assertThat(storedId).isSameAs(compositeId);
    String gameId = storedId.getGameId();
    assertThat(gameId).isEqualTo(GAME_ID);
    String userId = storedId.getUserId();
    assertThat(userId).isEqualTo(USER_ID);
  }

  @Test
  void testTheEmptyGameUserDeserializesThroughItsNoArgsConstructor() {

    TicTacToeGameUser gameUser = new TicTacToeGameUser();
    TicTacToeGameUserId compositeId = new TicTacToeGameUserId(GAME_ID, SECOND_USER_ID);

    gameUser.setTictactoeGameUserId(compositeId);

    TicTacToeGameUserId storedId = gameUser.getTictactoeGameUserId();
    assertThat(storedId).isSameAs(compositeId);
  }

  @Test
  void testTheGameCarriesItsPlayers() {

    TicTacToeGameUserId firstId = new TicTacToeGameUserId(GAME_ID, WINNER_USERNAME);
    TicTacToeGameUser firstUser = new TicTacToeGameUser(firstId);
    TicTacToeGameUserId secondId = new TicTacToeGameUserId(GAME_ID, SECOND_USER_ID);
    TicTacToeGameUser secondUser = new TicTacToeGameUser(secondId);
    Set<TicTacToeGameUser> users = Set.of(firstUser, secondUser);

    TicTacToeGame game = new TicTacToeGame(GAME_ID, WINNER_USERNAME, users);

    Set<TicTacToeGameUser> storedUsers = game.getUsers();
    assertThat(storedUsers).containsExactlyInAnyOrder(firstUser, secondUser);
    String gameId = game.getId();
    assertThat(gameId).isEqualTo(GAME_ID);
  }
}
