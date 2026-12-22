package com.platform.hangman.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link UserServiceException}: the exception keeps the failure message of the user
 * service call and is raised as an unchecked exception.
 */
class UserServiceExceptionTest {

  private static final String MESSAGE = "user service unavailable";

  @Test
  void shouldKeepTheGivenMessage() {

    UserServiceException exception =
        assertThrows(
            UserServiceException.class,
            () -> {
              throw new UserServiceException(MESSAGE);
            });

    assertEquals(MESSAGE, exception.getMessage());
  }
}
