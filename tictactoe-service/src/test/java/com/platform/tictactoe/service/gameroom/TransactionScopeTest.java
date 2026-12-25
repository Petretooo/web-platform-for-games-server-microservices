package com.platform.tictactoe.service.gameroom;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.tictactoe.dto.TicTacToePlayerDto;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionAttribute;

/**
 * DB-05: read methods must run in read-only transactions and writers in read-write ones.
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
    assertThat(isReadOnly(TicTacToeGameRoomServiceImpl.class, "getAllRooms")).isTrue();
    assertThat(isReadOnly(TicTacToeGameRoomServiceImpl.class, "getRoom", String.class)).isTrue();
  }

  @Test
  void lockedLoadsAreReadWrite() throws Exception {
    assertThat(isReadOnly(TicTacToeGameRoomServiceImpl.class, "getRoomForUpdate", String.class))
        .isFalse();
    Class<?> gameService =
        Class.forName("com.platform.tictactoe.service.game.TicTacToeGameServiceImpl");
    assertThat(isReadOnly(gameService, "getGameForUpdate", String.class)).isFalse();
    Class<?> multiplayer =
        Class.forName("com.platform.tictactoe.service.multiplayer.TicTacToeMultiplayerServiceImpl");
    assertThat(
            isReadOnly(
                multiplayer,
                "validateTry",
                com.platform.tictactoe.model.TicTacToeGameRoom.class,
                com.platform.tictactoe.dto.TicTacToeDto.class))
        .isFalse();
  }

  @Test
  void roomWritersAreReadWrite() throws Exception {
    assertThat(isReadOnly(TicTacToeGameRoomServiceImpl.class, "createRoom", String.class))
        .isFalse();
    assertThat(isReadOnly(TicTacToeGameRoomServiceImpl.class, "deleteRoom", String.class))
        .isFalse();
    assertThat(isReadOnly(TicTacToeGameRoomServiceImpl.class, "joinRoom", TicTacToePlayerDto.class))
        .isFalse();
    assertThat(
            isReadOnly(TicTacToeGameRoomServiceImpl.class, "leaveRoom", TicTacToePlayerDto.class))
        .isFalse();
    assertThat(
            isReadOnly(TicTacToeGameRoomServiceImpl.class, "closeRoom", String.class, String.class))
        .isFalse();
  }

  @Test
  void gameReadsAreReadOnlyAndWritersAreReadWrite() throws Exception {
    Class<?> gameService =
        Class.forName("com.platform.tictactoe.service.game.TicTacToeGameServiceImpl");
    assertThat(isReadOnly(gameService, "getAllGames")).isTrue();
    assertThat(isReadOnly(gameService, "getGame", String.class)).isTrue();
    assertThat(isReadOnly(gameService, "createGame")).isFalse();
    assertThat(isReadOnly(gameService, "deleteGame", String.class)).isFalse();
    assertThat(isReadOnly(gameService, "updateGameWinner", String.class, String.class)).isFalse();
  }
}
