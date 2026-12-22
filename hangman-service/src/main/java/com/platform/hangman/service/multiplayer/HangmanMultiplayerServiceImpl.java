package com.platform.hangman.service.multiplayer;

import com.platform.hangman.client.UserServiceClient;
import com.platform.hangman.dto.GameRoomInfoDto;
import com.platform.hangman.dto.GameRoomResultsDto;
import com.platform.hangman.dto.GameRoomTryDto;
import com.platform.hangman.dto.RoomUserDto;
import com.platform.hangman.dto.User;
import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameRoom;
import com.platform.hangman.model.HangmanGameStats;
import com.platform.hangman.model.UserStats;
import com.platform.hangman.service.game.HangmanGameService;
import com.platform.hangman.service.gameroom.HangmanGameRoomService;
import com.platform.hangman.service.gamestats.GameStatsService;
import com.platform.hangman.service.rank.RankService;
import com.platform.hangman.service.userstats.UserStatsService;
import com.platform.hangman.util.GameStatus;
import com.platform.hangman.util.UserServiceException;
import java.util.Arrays;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
@RequiredArgsConstructor
public class HangmanMultiplayerServiceImpl implements HangmanMultiplayerService {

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
  private final UserServiceClient userServiceClient;

  /**
   * The service managing the leaderboard.
   */
  private final RankService rankService;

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

    // GAME-07: resolve the room and the actor from authoritative state and
    // reject missing/unknown players before dereferencing anything.
    if (infoDto == null || message == null || message.getUserId() == null) {
      return infoDto;
    }
    User user = fetchUserById(message.getUserId());
    if (user == null || user.getUserId() == null) {
      return infoDto;
    }

    // GAME-03: do not apply a try to a closed (terminal) room.
    HangmanGameRoom room = this.gameRoomService.getGameRoom(gameRoomId);
    boolean roomInactive = room == null || !room.isActive();
    if (roomInactive) {
      return infoDto;
    }

    // GAME-07: never trust a submitted game id - use the game attached to
    // the actor's slot on the room entity.
    HangmanGame game = gameForPlayer(room, user.getUserId());
    if (game == null) {
      return infoDto;
    }
    gameService.enterCharacter(game.getId(), message.getMessage());

    return infoDto;
  }

  private HangmanGame gameForPlayer(HangmanGameRoom room, String userId) {

    if (userId.equalsIgnoreCase(room.getFirstUserId())) {
      return room.getFirstUserGame();
    }
    if (userId.equalsIgnoreCase(room.getSecondUserId())) {
      return room.getSecondUserGame();
    }
    return null;
  }

  private GameRoomResultsDto resultGame(
      String gameRoomId, RoomUserDto userDto, RoomUserDto competitorDto) {

    HangmanGameRoom room = this.gameRoomService.getGameRoom(gameRoomId);

    // GAME-03: a closed room (won, drawn, abandoned or expired) is terminal -
    // never re-save stats or re-decide the outcome for it. The rejection is
    // deterministic: a tryAgain result with no winner/loser/draw, not a silent null.
    boolean roomInactive = room == null || !room.isActive();
    if (roomInactive) {
      GameRoomResultsDto rejected = new GameRoomResultsDto();
      rejected.setTryAgain(true);
      return rejected;
    }

    // GAME-07: resolve both games from the room entity, not from the
    // client-relayed game ids; a missing slot or game is a controlled null.
    HangmanGame userGame = gameForPlayer(room, userDto.getUserId());
    HangmanGame competitorGame = gameForPlayer(room, competitorDto.getUserId());
    if (userGame == null || competitorGame == null) {
      return null;
    }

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
      case COMPETITOR_WORD_SOLVED -> {
        saveMatchResults(userGame, GameStatus.LOST);
        saveMatchResults(competitorGame, GameStatus.WON);
        room.setActive(false);
        yield new GameRoomResultsDto(competitorDto.getUserId(), userDto.getUserId());
      }
      case COMPETITOR_OUT_OF_TRIES -> {
        saveMatchResults(userGame, GameStatus.WON);
        saveMatchResults(competitorGame, GameStatus.LOST);
        room.setActive(false);
        GameRoomResultsDto outOfTries = new GameRoomResultsDto(competitorDto.getUserId());
        outOfTries.setWinnerId(userDto.getUserId());
        outOfTries.setLoserId(competitorDto.getUserId());
        yield outOfTries;
      }
      case ONGOING -> null;
    };
  }

  /**
   * GAME-08 parallel-guessing rules, decided from authoritative state before any stats are
   * saved. Precedence (first match wins):
   *
   * <ol>
   *   <li>Both players solved their word: DRAW.
   *   <li>Exactly one player solved their word: that player wins, even if the other player is
   *       also out of tries (a solved word beats exhaustion).
   *   <li>Both players are out of tries: DRAW.
   *   <li>Exactly one player is out of tries: the other player wins.
   *   <li>Otherwise the match is ONGOING.
   * </ol>
   */
  private static MatchOutcome decideOutcome(HangmanGame userGame, HangmanGame competitorGame) {
    boolean userSolved = isSolved(userGame);
    boolean competitorSolved = isSolved(competitorGame);
    if (userSolved && competitorSolved) {
      return MatchOutcome.DRAW;
    }
    if (userSolved) {
      return MatchOutcome.WORD_SOLVED;
    }
    if (competitorSolved) {
      return MatchOutcome.COMPETITOR_WORD_SOLVED;
    }
    boolean userOutOfTries = userGame.getNumberTries() <= 0;
    boolean competitorOutOfTries = competitorGame.getNumberTries() <= 0;
    if (userOutOfTries && competitorOutOfTries) {
      return MatchOutcome.DRAW;
    }
    if (userOutOfTries) {
      return MatchOutcome.SENDER_OUT_OF_TRIES;
    }
    if (competitorOutOfTries) {
      return MatchOutcome.COMPETITOR_OUT_OF_TRIES;
    }
    return MatchOutcome.ONGOING;
  }

  private static boolean isSolved(HangmanGame game) {
    return game.getCurrentWord() != null
        && game.getHiddenWord() != null
        && game.getCurrentWord().contentEquals(new String(game.getHiddenWord()));
  }

  /** Terminal outcome of a multiplayer match, decided before any stats are saved. */
  private enum MatchOutcome {
    DRAW,
    SENDER_OUT_OF_TRIES,
    COMPETITOR_OUT_OF_TRIES,
    WORD_SOLVED,
    COMPETITOR_WORD_SOLVED,
    ONGOING
  }

  private void saveMatchResults(HangmanGame game, GameStatus status) {

    HangmanGameStats gameStat = gameStatsService.updateGameStatsBuStatus(game.getId(), status);
    UserStats stat = userStatsService.update(game);
    rankService.saveRank(stat, gameStat);
  }

  private User fetchUserById(String userId) {

    try {
      return userServiceClient.findById(userId);
    } catch (Exception e) {
      throw new UserServiceException(e.getMessage());
    }
  }
}
