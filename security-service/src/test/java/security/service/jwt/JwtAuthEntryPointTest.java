package security.service.jwt;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationServiceException;

/**
 * Unit tests for {@link JwtAuthEntryPoint}: every unauthenticated request reaching the security
 * chain is answered with the fixed 401 wire contract.
 */
class JwtAuthEntryPointTest {

  private static final int UNAUTHORIZED = 401;

  private static final String UNAUTHORIZED_MESSAGE = "Error -> Unauthorized";

  private static final String FAILURE_MESSAGE = "Full authentication is required";

  private final JwtAuthEntryPoint jwtAuthEntryPoint = new JwtAuthEntryPoint();

  @Test
  void testCommenceAnswersWithTheUnauthorizedContract() throws Exception {

    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    AuthenticationServiceException authException =
        new AuthenticationServiceException(FAILURE_MESSAGE);

    jwtAuthEntryPoint.commence(request, response, authException);

    assertThat(response.getStatus()).isEqualTo(UNAUTHORIZED);
    assertThat(response.getErrorMessage()).isEqualTo(UNAUTHORIZED_MESSAGE);
  }
}
