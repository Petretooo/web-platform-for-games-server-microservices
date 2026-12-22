package com.platform.hangman.util;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link CharacterNotFoundException}: the preserved constructor quirk drops the given
 * text, so the exception always carries a null message no matter what is passed in.
 */
class CharacterNotFoundExceptionTest {

  private static final String MESSAGE = "character not found";

  @Test
  void shouldDropTheGivenMessage() {

    CharacterNotFoundException exception =
        assertThrows(
            CharacterNotFoundException.class,
            () -> {
              throw new CharacterNotFoundException(MESSAGE);
            });

    assertNull(exception.getMessage());
  }
}
