package com.platform.tictactoe.multiplayer.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link TicTacToeServiceException}: the exception carries the upstream failure
 * message unchanged and is an unchecked runtime failure.
 */
class TicTacToeServiceExceptionTest {

  private static final String FAILURE_MESSAGE = "game service unreachable";

  @Test
  void testTheExceptionCarriesTheUpstreamFailureMessage() {

    TicTacToeServiceException exception = new TicTacToeServiceException(FAILURE_MESSAGE);

    String message = exception.getMessage();
    assertThat(message).isEqualTo(FAILURE_MESSAGE);
    assertThat(exception).isInstanceOf(RuntimeException.class);
  }
}
