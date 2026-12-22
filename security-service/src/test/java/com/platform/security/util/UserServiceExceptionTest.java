package com.platform.security.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link UserServiceException}: the exception is an unchecked failure carrying the
 * message of the failed call to the user service.
 */
class UserServiceExceptionTest {

  private static final String FAILURE_MESSAGE = "connection refused";

  @Test
  void testTheMessageIsCarriedByTheException() {

    UserServiceException exception = new UserServiceException(FAILURE_MESSAGE);

    assertThat(exception).isInstanceOf(RuntimeException.class);
    assertThat(exception).hasMessage(FAILURE_MESSAGE);
  }
}
