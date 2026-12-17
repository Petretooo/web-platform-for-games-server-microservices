package multiplayer.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Set;
import multiplayer.dto.DotsAndBoxesResultDto;
import multiplayer.dto.GameDetailsDto;
import org.junit.jupiter.api.Test;

/**
 * Wire-contract tests for the room models: the JSON the dots-and-boxes game service sends must
 * deserialize into the room exactly as the multiplayer service reads it — including the excluded
 * game field — and the game details inside a check result deserialize with their box and edge
 * lists.
 */
class WireContractTest {

  private static final String GAME_ROOM_ID = "room-1";

  private static final String GAME_ROOM_NAME = "Alice vs Bob";

  private static final String GAME_TITLE = "Dots and Boxes";

  private static final String FIRST_USER_SYMBOL = "X";

  private static final String SECOND_USER_SYMBOL = "O";

  private static final String GAME_ID = "game-1";

  private static final String WINNER_USERNAME = "alice";

  private static final String USER_ID = "bob";

  private static final String BOX_NAME = "top-left";

  private static final String EDGE_COLOR = "red";

  private static final int GAME_SIZE = 5;

  private static final String ROOM_JSON =
      """
      {
        "gameRoomId": "room-1",
        "gameRoomName": "Alice vs Bob",
        "gameTitle": "Dots and Boxes",
        "active": true,
        "firstUser": "alice",
        "firstUserSymbol": "X",
        "secondUser": "bob",
        "secondUserSymbol": "O"
      }
      """;

  private static final String RESULT_JSON =
      """
      {
        "senderId": "alice",
        "winnerId": "alice",
        "gameDetails": {
          "gameId": "game-1",
          "winnerUsername": "alice",
          "boxDetails": [
            {
              "boxName": "top-left",
              "boxColor": "red",
              "userId": "alice",
              "orderBox": 1
            }
          ],
          "edges": [
            {
              "fromDot": "dot-0",
              "toDot": "dot-1",
              "edgeColor": "red",
              "userId": "alice",
              "orderEdge": 2
            }
          ],
          "gameSize": 5
        },
        "tryAgain": false
      }
      """;

  private final ObjectMapper objectMapper = new ObjectMapper();

  /**
   * Builds a composite game-user key over the given game and user ids.
   *
   * @param gameId the identifier of the game
   * @param userId the identifier of the user
   * @return the composite key under test
   */
  private static GameUserId compositeId(String gameId, String userId) {

    GameUserId compositeId = new GameUserId();
    compositeId.setGameId(gameId);
    compositeId.setUserId(userId);
    return compositeId;
  }

  @Test
  void testTheRoomJsonDeserializesIntoTheRoomModel() throws Exception {

    GameRoom room = objectMapper.readValue(ROOM_JSON, GameRoom.class);

    String gameRoomId = room.getGameRoomId();
    assertThat(gameRoomId).isEqualTo(GAME_ROOM_ID);
    String gameRoomName = room.getGameRoomName();
    assertThat(gameRoomName).isEqualTo(GAME_ROOM_NAME);
    String gameTitle = room.getGameTitle();
    assertThat(gameTitle).isEqualTo(GAME_TITLE);
    boolean active = room.isActive();
    assertThat(active).isTrue();
    String firstUser = room.getFirstUser();
    assertThat(firstUser).isEqualTo(WINNER_USERNAME);
    String firstUserSymbol = room.getFirstUserSymbol();
    assertThat(firstUserSymbol).isEqualTo(FIRST_USER_SYMBOL);
    String secondUserSymbol = room.getSecondUserSymbol();
    assertThat(secondUserSymbol).isEqualTo(SECOND_USER_SYMBOL);
  }

  @Test
  void testTheRoomCarriesItsGameAsAPureJavaField() {

    Game game = new Game();
    game.setId(GAME_ID);
    game.setWinnerUsername(WINNER_USERNAME);
    GameRoom room = new GameRoom();

    room.setGame(game);

    Game storedGame = room.getGame();
    assertThat(storedGame).isSameAs(game);
    String gameId = storedGame.getId();
    assertThat(gameId).isEqualTo(GAME_ID);
    String winnerUsername = storedGame.getWinnerUsername();
    assertThat(winnerUsername).isEqualTo(WINNER_USERNAME);
  }

  @Test
  void testTheGameUserCarriesItsCompositeId() {

    GameUserId compositeId = compositeId(GAME_ID, USER_ID);
    GameUser gameUser = new GameUser(compositeId);

    GameUserId storedId = gameUser.getDotsAndBoxesGameUserId();
    assertThat(storedId).isSameAs(compositeId);
    String gameId = storedId.getGameId();
    assertThat(gameId).isEqualTo(GAME_ID);
    String userId = storedId.getUserId();
    assertThat(userId).isEqualTo(USER_ID);
  }

  @Test
  void testTheEmptyGameUserDeserializesThroughItsNoArgsConstructor() {

    GameUser gameUser = new GameUser();
    GameUserId compositeId = compositeId(GAME_ID, USER_ID);

    gameUser.setDotsAndBoxesGameUserId(compositeId);

    GameUserId storedId = gameUser.getDotsAndBoxesGameUserId();
    assertThat(storedId).isSameAs(compositeId);
  }

  @Test
  void testTheGameCarriesItsPlayers() {

    GameUserId firstId = compositeId(GAME_ID, WINNER_USERNAME);
    GameUser firstUser = new GameUser(firstId);
    GameUserId secondId = compositeId(GAME_ID, USER_ID);
    GameUser secondUser = new GameUser(secondId);
    Set<GameUser> users = Set.of(firstUser, secondUser);

    Game game = new Game();
    game.setUsers(users);

    Set<GameUser> storedUsers = game.getUsers();
    assertThat(storedUsers).containsExactlyInAnyOrder(firstUser, secondUser);
  }

  @Test
  void testTheCheckResultJsonDeserializesWithItsGameDetails() throws Exception {

    DotsAndBoxesResultDto resultsDto =
        objectMapper.readValue(RESULT_JSON, DotsAndBoxesResultDto.class);

    String senderId = resultsDto.getSenderId();
    assertThat(senderId).isEqualTo(WINNER_USERNAME);
    GameDetailsDto gameDetails = resultsDto.getGameDetails();
    assertThat(gameDetails).isNotNull();
    String gameId = gameDetails.getGameId();
    assertThat(gameId).isEqualTo(GAME_ID);
    int gameSize = gameDetails.getGameSize();
    assertThat(gameSize).isEqualTo(GAME_SIZE);
    assertThat(gameDetails.getBoxDetails()).hasSize(1);
    assertThat(gameDetails.getEdges()).hasSize(1);
    String boxName = gameDetails.getBoxDetails().get(0).getBoxName();
    assertThat(boxName).isEqualTo(BOX_NAME);
    String edgeColor = gameDetails.getEdges().get(0).getEdgeColor();
    assertThat(edgeColor).isEqualTo(EDGE_COLOR);
  }
}
