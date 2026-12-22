package com.platform.security.service.jwt;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationServiceException;

/**
 * Unit tests for {@link JwtAuthEntryPoint}: every unauthenticated request reaching the security
 * chain is answered with 401 and the standardized {@code ProblemDetail} body (API-02), carrying
 * the fixed unauthorized message as its detail.
 */
class JwtAuthEntryPointTest {

  private static final int UNAUTHORIZED = 401;

  private static final String UNAUTHORIZED_MESSAGE = "Error -> Unauthorized";

  private static final String FAILURE_MESSAGE = "Full authentication is required";

  private final JwtAuthEntryPoint jwtAuthEntryPoint =
      new JwtAuthEntryPoint(new Jackson2ObjectMapperBuilder().build());

  @Test
  void testCommenceAnswersWithTheUnauthorizedProblemDetail() throws Exception {

    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRequestURI("/api/v1/hangman/games");
    MockHttpServletResponse response = new MockHttpServletResponse();

    AuthenticationServiceException authException =
        new AuthenticationServiceException(FAILURE_MESSAGE);

    jwtAuthEntryPoint.commence(request, response, authException);

    assertThat(response.getStatus()).isEqualTo(UNAUTHORIZED);
    assertThat(response.getContentType()).startsWith("application/problem+json");

    JsonNode body =
        new Jackson2ObjectMapperBuilder().build().readTree(response.getContentAsByteArray());
    assertThat(body.get("type").asText()).isEqualTo("/errors/unauthorized");
    assertThat(body.get("status").asInt()).isEqualTo(UNAUTHORIZED);
    assertThat(body.get("detail").asText()).isEqualTo(UNAUTHORIZED_MESSAGE);
    assertThat(body.get("instance").asText()).isEqualTo("/api/v1/hangman/games");
    assertThat(body.get("requestId").asText()).isNotBlank();
    assertThat(response.getHeader("X-Request-Id")).isEqualTo(body.get("requestId").asText());
  }
}
