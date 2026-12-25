package com.platform.hangman.service.multiplayer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.common.room.RoomState;
import com.platform.common.room.RoomStateMachine;
import com.platform.hangman.client.UserServiceClient;
import com.platform.hangman.dto.GameRoomInfoDto;
import com.platform.hangman.dto.GameRoomResultDto;
import com.platform.hangman.dto.GameRoomTryDto;
import com.platform.hangman.dto.RoomUserDto;
import com.platform.hangman.dto.User;
import com.platform.hangman.model.AcceptedMove;
import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameRoom;
import com.platform.hangman.repository.acceptedmove.AcceptedMoveRepository;
import com.platform.hangman.rules.HangmanRules;
import com.platform.hangman.rules.HangmanRules.MatchOutcome;
import com.platform.hangman.service.completion.GameCompletionService;
import com.platform.hangman.service.game.HangmanGameService;
import com.platform.hangman.service.gameroom.HangmanGameRoomService;
import com.platform.hangman.util.GameStatus;
import com.platform.hangman.util.UserServiceException;
import java.util.Arrays;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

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
// GAME-11: write transaction - finalizing a match mutates stats and deactivates the
// room, so the room is locked for the whole check-and-finalize instead of being read
// read-only.
@Transactional
@RequiredArgsConstructor
public class HangmanMultiplayerServiceImpl implements HangmanMultiplayerService {

  /**
   * The service managing the hangman games inside the rooms.
   */
  private final HangmanGameService gameService;

  /**
   * The service managing the multiplayer hangman rooms.
   */
  private final HangmanGameRoomService gameRoomService;

  /**
   * The template used to resolve users by database id.
   */
  private final UserServiceClient userServiceClient;

  /**
   * The service completing finished games atomically (GAME-15).
   */
  private final GameCompletionService gameCompletionService;

  /**
   * The store of accepted tries for idempotency (GAME-14).
   */
  private final AcceptedMoveRepository acceptedMoveRepository;

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Override
  public GameRoomResultDto validateTry(GameRoomInfoDto infoDto, GameRoomTryDto message) {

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

    GameRoomResultDto resultsDto =
        resultGame(infoDto.getGameRoomId(), userDto, competitorDto, message);

    return resultsDto;
  }

  @Transactional
  @Override
  public GameRoomInfoDto recordTry(String gameRoomId, GameRoomTryDto message) {

    GameRoomInfoDto infoDto = this.gameRoomService.getRoomInfo(gameRoomId);

    // GAME-07: resolve the room and the actor from authoritative state and
    // reject missing/unknown players before dereferencing anything.
    if (infoDto == null || message == null || message.getUserId() == null) {
      return infoDto;
    }

    // GAME-14: a retry of an already-accepted try returns the stored snapshot
    // verbatim instead of applying the letter a second time.
    if (message.getMoveId() != null) {
      GameRoomInfoDto stored = findStoredResult(gameRoomId, message.getMoveId());
      if (stored != null) {
        return stored;
      }
    }

    // GAME-14: a try played against a stale version is rejected with the
    // current snapshot as resync metadata; the client re-reads the room
    // instead of double-applying a try.
    boolean staleVersion =
        message.getExpectedVersion() != null
            && message.getExpectedVersion() != infoDto.getGameVersion();
    if (staleVersion) {
      return infoDto;
    }

    User user = fetchUserById(message.getUserId());
    if (user == null || user.getUserId() == null) {
      return infoDto;
    }

    // GAME-03: do not apply a try to a closed (terminal) room. GAME-11: the locked
    // load serializes concurrent tries on the room (getRoomInfo above already locked
    // it in this transaction, so this returns the same managed instance).
    HangmanGameRoom room = this.gameRoomService.getRoomForUpdate(gameRoomId);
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
    gameService.submitLetter(game.getId(), message.getMessage());

    // GAME-13: the first accepted try starts the game.
    RoomState current = RoomStateMachine.stateOrCreated(room.getRoomState());
    if (current == RoomState.WAITING || current == RoomState.READY) {
      room.setRoomState(RoomStateMachine.transition(current, RoomState.RUNNING));
      room.setActive(RoomStateMachine.isActive(room.getRoomState()));
    }

    // GAME-14: every accepted try bumps the authoritative room version.
    room.setVersion(room.getVersion() + 1);
    infoDto.setGameVersion(room.getVersion());

    // GAME-14: persist the accepted snapshot so a retry with the same moveId
    // returns it instead of applying the try again.
    if (message.getMoveId() != null) {
      storeResult(gameRoomId, message, infoDto);
    }

    return infoDto;
  }

  private GameRoomInfoDto findStoredResult(String gameRoomId, String moveId) {

    return this.acceptedMoveRepository
        .findByGameRoomIdAndMoveId(gameRoomId, moveId)
        .flatMap(stored -> {
          try {
            return Optional.of(
                this.objectMapper.readValue(stored.getResultJson(), GameRoomInfoDto.class));
          } catch (JsonProcessingException exception) {
            // Unreadable stored snapshot: fall through to normal handling,
            // where the version and room guards still apply.
            return Optional.empty();
          }
        })
        .orElse(null);
  }

  private void storeResult(String gameRoomId, GameRoomTryDto message, GameRoomInfoDto infoDto) {

    try {
      AcceptedMove accepted = new AcceptedMove();
      accepted.setGameRoomId(gameRoomId);
      accepted.setMoveId(message.getMoveId());
      accepted.setSenderId(message.getUserId());
      accepted.setResultJson(this.objectMapper.writeValueAsString(infoDto));
      accepted.setResultingVersion(infoDto.getGameVersion());
      this.acceptedMoveRepository.save(accepted);
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("Could not persist accepted try result", exception);
    }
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

  private GameRoomResultDto resultGame(
      String gameRoomId, RoomUserDto userDto, RoomUserDto competitorDto, GameRoomTryDto message) {

    // GAME-11: lock the room first, so two concurrent finalizations cannot both see
    // an active room and record the match twice.
    HangmanGameRoom room = this.gameRoomService.getRoomForUpdate(gameRoomId);

    // GAME-14: a check played against a stale version is rejected with the
    // current version as resync metadata instead of finalizing on old state.
    boolean staleVersion =
        message != null
            && message.getExpectedVersion() != null
            && room != null
            && message.getExpectedVersion() != room.getVersion();
    if (staleVersion) {
      GameRoomResultDto rejected = new GameRoomResultDto();
      rejected.setTryAgain(true);
      rejected.setGameVersion(room.getVersion());
      rejected.setMoveId(message.getMoveId());
      return rejected;
    }

    // GAME-03: a closed room (won, drawn, abandoned or expired) is terminal -
    // never re-save stats or re-decide the outcome for it. The rejection is
    // deterministic: a tryAgain result with no winner/loser/draw, not a silent null.
    boolean roomInactive = room == null || !room.isActive();
    if (roomInactive) {
      GameRoomResultDto rejected = new GameRoomResultDto();
      rejected.setTryAgain(true);
      if (room != null) {
        rejected.setGameVersion(room.getVersion());
      }
      if (message != null) {
        rejected.setMoveId(message.getMoveId());
      }
      return rejected;
    }

    // GAME-07: resolve both games from the room entity, not from the
    // client-relayed game ids; a missing slot or game is a controlled null.
    HangmanGame userGame = gameForPlayer(room, userDto.getUserId());
    HangmanGame competitorGame = gameForPlayer(room, competitorDto.getUserId());
    if (userGame == null || competitorGame == null) {
      return null;
    }

    MatchOutcome outcome =
        HangmanRules.decideOutcome(
            HangmanRules.isSolved(userGame.getCurrentWord(), userGame.getHiddenWord()),
            userGame.getNumberTries() <= 0,
            HangmanRules.isSolved(competitorGame.getCurrentWord(), competitorGame.getHiddenWord()),
            competitorGame.getNumberTries() <= 0);

    GameRoomResultDto decided =
        switch (outcome) {
          case DRAW -> {
            saveMatchResults(userGame, GameStatus.DRAW);
            saveMatchResults(competitorGame, GameStatus.DRAW);
            finishRoom(room);
            yield new GameRoomResultDto(true);
          }
          case SENDER_OUT_OF_TRIES -> {
            // The sender ran out of tries: the competitor wins, both players' stats are
            // saved and the room is deactivated so it leaves the lobby.
            saveMatchResults(userGame, GameStatus.LOST);
            saveMatchResults(competitorGame, GameStatus.WON);
            finishRoom(room);
            GameRoomResultDto outOfTries = new GameRoomResultDto(userDto.getUserId());
            outOfTries.setWinnerId(competitorDto.getUserId());
            outOfTries.setLoserId(userDto.getUserId());
            yield outOfTries;
          }
          case WORD_SOLVED -> {
            saveMatchResults(userGame, GameStatus.WON);
            saveMatchResults(competitorGame, GameStatus.LOST);
            finishRoom(room);
            yield new GameRoomResultDto(userDto.getUserId(), competitorDto.getUserId());
          }
          case COMPETITOR_WORD_SOLVED -> {
            saveMatchResults(userGame, GameStatus.LOST);
            saveMatchResults(competitorGame, GameStatus.WON);
            finishRoom(room);
            yield new GameRoomResultDto(competitorDto.getUserId(), userDto.getUserId());
          }
          case COMPETITOR_OUT_OF_TRIES -> {
            saveMatchResults(userGame, GameStatus.WON);
            saveMatchResults(competitorGame, GameStatus.LOST);
            finishRoom(room);
            GameRoomResultDto outOfTries = new GameRoomResultDto(competitorDto.getUserId());
            outOfTries.setWinnerId(userDto.getUserId());
            outOfTries.setLoserId(competitorDto.getUserId());
            yield outOfTries;
          }
          case ONGOING -> null;
        };

    // GAME-14: stamp every decided result with the authoritative version and
    // the move id so clients can resync and match retries.
    if (decided != null) {
      decided.setGameVersion(room.getVersion());
      if (message != null) {
        decided.setMoveId(message.getMoveId());
      }
    }
    return decided;
  }

  /** Transitions a decided room to FINISHED through the guarded state machine (GAME-13). */
  private void finishRoom(HangmanGameRoom room) {

    RoomState current = RoomStateMachine.stateOrCreated(room.getRoomState());
    if (!RoomStateMachine.isTerminal(current)) {
      if (current == RoomState.CREATED) {
        room.setRoomState(RoomStateMachine.transition(current, RoomState.WAITING));
        current = RoomState.WAITING;
      }
      room.setRoomState(RoomStateMachine.moveTo(current, RoomState.FINISHED));
    }
    room.setActive(RoomStateMachine.isActive(room.getRoomState()));
  }

  private void saveMatchResults(HangmanGame game, GameStatus status) {

    // GAME-15: game stats, user stats, rank and the completion ledger/outbox
    // row are recorded in one transaction by the completion service.
    gameCompletionService.completeGame(game.getId(), status);
  }

  private User fetchUserById(String userId) {

    try {
      return userServiceClient.findById(userId);
    } catch (RestClientException e) {
      throw new UserServiceException(e.getMessage(), e);
    }
  }
}
