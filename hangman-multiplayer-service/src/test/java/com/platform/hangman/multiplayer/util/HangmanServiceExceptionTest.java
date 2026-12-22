package com.platform.hangman.multiplayer.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link HangmanServiceException}: the exception is an unchecked failure carrying
 * the upstream message.
 */
class HangmanServiceExceptionTest {

  private static final String FAILURE_MESSAGE = "game service unreachable";

  @Test
  void testTheMessageIsCarriedByTheException() {

    HangmanServiceException exception = new HangmanServiceException(FAILURE_MESSAGE);

    assertThat(exception).isInstanceOf(RuntimeException.class);
    assertThat(exception).hasMessage(FAILURE_MESSAGE);
  }
}
