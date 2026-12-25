package com.platform.hangman.service.gameroom;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.hangman.dto.GameRoomTryDto;
import com.platform.hangman.dto.HangmanPlayerDto;
import com.platform.hangman.dto.User;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionAttribute;

/**
 * DB-05: read methods must run in read-only transactions and writers in read-write ones.
 * {@code getRoomInfo}/{@code toGameRoomInfoDto} stay read-write: they create games and stats
 * rows as a side effect of resolving a room.
 */
class TransactionScopeTest {

  private final AnnotationTransactionAttributeSource attributeSource =
      new AnnotationTransactionAttributeSource();

  private boolean isReadOnly(Class<?> type, String methodName, Class<?>... parameterTypes)
      throws Exception {
    TransactionAttribute attribute =
        attributeSource.getTransactionAttribute(type.getMethod(methodName, parameterTypes), type);
    assertThat(attribute)
        .as("transaction attribute for %s.%s", type.getSimpleName(), methodName)
        .isNotNull();
    return attribute.isReadOnly();
  }

  @Test
  void roomReadsAreReadOnly() throws Exception {
    assertThat(isReadOnly(HangmanGameRoomServiceImpl.class, "getAllRooms")).isTrue();
    assertThat(isReadOnly(HangmanGameRoomServiceImpl.class, "getRoom", String.class)).isTrue();
  }

  @Test
  void lockedLoadsAndMultiplayerWritesAreReadWrite() throws Exception {
    assertThat(isReadOnly(HangmanGameRoomServiceImpl.class, "getRoomForUpdate", String.class))
        .isFalse();
    Class<?> multiplayer =
        Class.forName("com.platform.hangman.service.multiplayer.HangmanMultiplayerServiceImpl");
    assertThat(
            isReadOnly(
                multiplayer,
                "validateTry",
                com.platform.hangman.dto.GameRoomInfoDto.class,
                com.platform.hangman.dto.GameRoomTryDto.class))
        .isFalse();
    assertThat(
            isReadOnly(
                multiplayer,
                "recordTry",
                String.class,
                com.platform.hangman.dto.GameRoomTryDto.class))
        .isFalse();
  }

  @Test
  void roomWritersAreReadWrite() throws Exception {
    assertThat(isReadOnly(HangmanGameRoomServiceImpl.class, "createRoom", String.class)).isFalse();
    assertThat(isReadOnly(HangmanGameRoomServiceImpl.class, "deleteRoom", String.class)).isFalse();
    assertThat(isReadOnly(HangmanGameRoomServiceImpl.class, "getRoomInfo", String.class)).isFalse();
    assertThat(
            isReadOnly(
                HangmanGameRoomServiceImpl.class,
                "toGameRoomInfoDto",
                com.platform.hangman.model.HangmanGameRoom.class))
        .isFalse();
    assertThat(isReadOnly(HangmanGameRoomServiceImpl.class, "joinRoom", HangmanPlayerDto.class))
        .isFalse();
    assertThat(isReadOnly(HangmanGameRoomServiceImpl.class, "leaveRoom", HangmanPlayerDto.class))
        .isFalse();
    assertThat(
            isReadOnly(
                HangmanGameRoomServiceImpl.class, "recordTry", String.class, GameRoomTryDto.class))
        .isFalse();
  }

  @Test
  void gameReadsAreReadOnlyAndWritersAreReadWrite() throws Exception {
    Class<?> gameService =
        Class.forName("com.platform.hangman.service.game.HangmanGameServiceImpl");
    assertThat(isReadOnly(gameService, "getGame", String.class)).isTrue();
    assertThat(isReadOnly(gameService, "getRunningGames")).isTrue();
    assertThat(isReadOnly(gameService, "submitLetter", String.class, String.class)).isFalse();
    assertThat(isReadOnly(gameService, "createGame", User.class)).isFalse();
    assertThat(isReadOnly(gameService, "createGameWithWord", User.class, String.class)).isFalse();
    assertThat(isReadOnly(gameService, "deleteGame", String.class)).isFalse();
  }
}
