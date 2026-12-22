package com.platform.dotsandboxes.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link UserServiceException}: the exception is a runtime error carrying the
 * failure message of the user service call.
 */
class UserServiceExceptionTest {

  private static final String ERROR_MESSAGE = "user service unreachable";

  @Test
  void testExceptionCarriesTheFailureMessage() {

    UserServiceException exception = new UserServiceException(ERROR_MESSAGE);

    assertThat(exception).isInstanceOf(RuntimeException.class);
    assertThat(exception.getMessage()).isEqualTo(ERROR_MESSAGE);
  }
}
