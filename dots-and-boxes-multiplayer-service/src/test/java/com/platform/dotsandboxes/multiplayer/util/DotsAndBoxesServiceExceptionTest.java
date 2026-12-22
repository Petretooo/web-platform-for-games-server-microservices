package com.platform.dotsandboxes.multiplayer.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link DotsAndBoxesServiceException}: the exception carries the upstream failure
 * message unchanged and is an unchecked runtime failure.
 */
class DotsAndBoxesServiceExceptionTest {

  private static final String FAILURE_MESSAGE = "game service unreachable";

  @Test
  void testTheExceptionCarriesTheUpstreamFailureMessage() {

    DotsAndBoxesServiceException exception = new DotsAndBoxesServiceException(FAILURE_MESSAGE);

    String message = exception.getMessage();
    assertThat(message).isEqualTo(FAILURE_MESSAGE);
    assertThat(exception).isInstanceOf(RuntimeException.class);
  }
}
