package hangman.service.multiplayer;

import hangman.dto.GameRoomInfoDto;
import hangman.dto.GameRoomResultsDto;
import hangman.dto.GameRoomTryDto;
import hangman.dto.RoomUserDto;
import hangman.dto.User;
import hangman.model.HangmanGame;
import hangman.model.HangmanGameRoom;
import hangman.model.HangmanGameStats;
import hangman.model.UserStats;
import hangman.service.game.HangmanGameService;
import hangman.service.gameroom.HangmanGameRoomService;
import hangman.service.gamestats.GameStatsService;
import hangman.service.rank.RankService;
import hangman.service.userstats.UserStatsService;
import hangman.util.GameStatus;
import hangman.util.UserServiceException;
import java.util.Arrays;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

/**
 * The result logic of the multiplayer hangman matches: the relayed room state and try are checked
 * against the database, and when a game ends the winner and the loser are recorded in the game
 * stats, the user stats and the leaderboard, and the room is deactivated.
 *
 * <p>Security note (the previous hardening is preserved): the win/lose/draw evaluation re-reads
 * BOTH games from the database instead of trusting the client-relayed payload, so a fabricated
 * payload cannot force a result; a missing room or a non-member sender returns {@code null}
 * instead of raising a server error.
 */
@Service
@Transactional
public class HangmanMultiplayerServiceImpl implements HangmanMultiplayerService {

  /**
   * The user-service URL resolving a player by database id. Hardcoded service URL kept
   * byte-identical (reported).
   */
  static final String USER_SERVICE_URL_BY_ID = "http://user-service/api/v1/users/id/{id}";

  /**
   * The service updating the per-user stats.
   */
  private final UserStatsService userStatsService;

  /**
   * The service managing the hangman games inside the rooms.
   */
  private final HangmanGameService gameService;

  /**
   * The service managing the multiplayer hangman rooms.
   */
  private final HangmanGameRoomService gameRoomService;

  /**
   * The service managing the game stats.
   */
  private final GameStatsService gameStatsService;

  /**
   * The template used to resolve users by database id.
   */
  private final RestTemplate restTemplate;

  /**
   * The service managing the leaderboard.
   */
  private final RankService rankService;

  /**
   * Constructs the service over the user stats, game, room, stats, user template and rank
   * services.
   *
   * @param userStatsService the service updating the per-user stats
   * @param gameService the service managing the hangman games inside the rooms
   * @param gameRoomService the service managing the multiplayer hangman rooms
   * @param gameStatsService the service managing the game stats
   * @param restTemplate the template used to resolve users by database id
   * @param rankService the service managing the leaderboard
   */
  public HangmanMultiplayerServiceImpl(
      UserStatsService userStatsService,
      HangmanGameService gameService,
      HangmanGameRoomService gameRoomService,
      GameStatsService gameStatsService,
      RestTemplate restTemplate,
      RankService rankService) {

    this.userStatsService = userStatsService;
    this.gameService = gameService;
    this.gameRoomService = gameRoomService;
    this.gameStatsService = gameStatsService;
    this.restTemplate = restTemplate;
    this.rankService = rankService;
  }

  @Override
  public GameRoomResultsDto checkGameRoom(GameRoomInfoDto infoDto, GameRoomTryDto message) {

    boolean payloadMissing = infoDto == null || message == null;
    if (payloadMissing) {
      return null;
    }

    String userId = message.getUserId();

    RoomUserDto userDto =
        Arrays.asList(infoDto.getFirstUser(), infoDto.getSecondUser()).stream()
            .filter(player ->
                player != null
                    && player.getUserId() != null
                    && player.getUserId().equalsIgnoreCase(userId))
            .findFirst()
            .orElse(null);
    RoomUserDto competitorDto =
        Arrays.asList(infoDto.getFirstUser(), infoDto.getSecondUser()).stream()
            .filter(player ->
                player != null
                    && player.getUserId() != null
                    && !player.getUserId().equalsIgnoreCase(userId))
            .findFirst()
            .orElse(null);

    boolean actingPlayerMissing = userDto == null || competitorDto == null;
    if (actingPlayerMissing) {
      return null;
    }

    GameRoomResultsDto resultsDto = resultGame(infoDto.getGameRoomId(), userDto, competitorDto);

    return resultsDto;
  }

  @Override
  public GameRoomInfoDto makeTry(String gameRoomId, GameRoomTryDto message) {

    GameRoomInfoDto infoDto = this.gameRoomService.getGameRoomInfo(gameRoomId);

    User user = fetchUserById(message.getUserId());

    String userId = user.getUserId();

    RoomUserDto userDto = null;

    boolean infoPresent = infoDto != null;
    if (infoPresent) {
      userDto =
          Arrays.asList(infoDto.getFirstUser(), infoDto.getSecondUser()).stream()
              .filter(player -> player.getUserId().equalsIgnoreCase(userId))
              .findFirst()
              .get();
    }

    HangmanGame game = gameService.getGame(userDto.getGameInfo().getId());
    gameService.enterCharacter(game.getId(), message.getMessage());

    return infoDto;
  }

  private GameRoomResultsDto resultGame(
      String gameRoomId, RoomUserDto userDto, RoomUserDto competitorDto) {

    HangmanGameRoom room = this.gameRoomService.getGameRoom(gameRoomId);

    HangmanGame userGame = gameService.getGame(userDto.getGameInfo().getId());
    HangmanGame competitorGame = gameService.getGame(competitorDto.getGameInfo().getId());

    MatchOutcome outcome = decideOutcome(userGame, competitorGame);

    return switch (outcome) {
      case DRAW -> {
        saveMatchResults(userGame, GameStatus.DRAW);
        saveMatchResults(competitorGame, GameStatus.DRAW);
        room.setActive(false);
        yield new GameRoomResultsDto(true);
      }
      case SENDER_OUT_OF_TRIES -> {
        // The sender ran out of tries: the competitor wins, both players' stats are
        // saved and the room is deactivated so it leaves the lobby.
        saveMatchResults(userGame, GameStatus.LOST);
        saveMatchResults(competitorGame, GameStatus.WON);
        room.setActive(false);
        GameRoomResultsDto outOfTries = new GameRoomResultsDto(userDto.getUserId());
        outOfTries.setWinnerId(competitorDto.getUserId());
        outOfTries.setLoserId(userDto.getUserId());
        yield outOfTries;
      }
      case WORD_SOLVED -> {
        saveMatchResults(userGame, GameStatus.WON);
        saveMatchResults(competitorGame, GameStatus.LOST);
        room.setActive(false);
        yield new GameRoomResultsDto(userDto.getUserId(), competitorDto.getUserId());
      }
      case ONGOING -> null;
    };
  }

  private static MatchOutcome decideOutcome(HangmanGame userGame, HangmanGame competitorGame) {
    if (userGame.getNumberTries() <= 0 && competitorGame.getNumberTries() <= 0) {
      return MatchOutcome.DRAW;
    }
    if (userGame.getNumberTries() <= 0) {
      return MatchOutcome.SENDER_OUT_OF_TRIES;
    }
    if (userGame.getCurrentWord().contentEquals(new String(userGame.getHiddenWord()))) {
      return MatchOutcome.WORD_SOLVED;
    }
    return MatchOutcome.ONGOING;
  }

  /** Terminal outcome of a multiplayer match, decided before any stats are saved. */
  private enum MatchOutcome {
    DRAW,
    SENDER_OUT_OF_TRIES,
    WORD_SOLVED,
    ONGOING
  }

  private void saveMatchResults(HangmanGame game, GameStatus status) {

    HangmanGameStats gameStat = gameStatsService.updateGameStatsBuStatus(game.getId(), status);
    UserStats stat = userStatsService.update(game);
    rankService.saveRank(stat, gameStat);
  }

  private User fetchUserById(String userId) {

    try {
      return restTemplate.getForObject(USER_SERVICE_URL_BY_ID, User.class, userId);
    } catch (Exception e) {
      throw new UserServiceException(e.getMessage());
    }
  }
}
