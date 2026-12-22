package com.platform.gateway.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.support.NotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.json.ProblemDetailJacksonMixin;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ResponseStatusException;

/**
 * Unit tests for {@link GatewayErrorHandler}: routing failures become
 * standardized {@code ProblemDetail} bodies (API-02) instead of
 * Spring's default error shape.
 */
class GatewayErrorHandlerTest {

  private final GatewayErrorHandler handler = new GatewayErrorHandler(problemDetailMapper());

  @Test
  void unknownRouteReturns404ProblemDetail() throws Exception {

    MockServerWebExchange exchange =
        MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/unknown").build());

    handler.handle(exchange, NotFoundException.create(true, "No route")).block();

    assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    JsonNode body = problemBody(exchange);
    assertThat(body.get("type").asText()).isEqualTo("/errors/not-found");
    assertThat(body.get("status").asInt()).isEqualTo(404);
    assertThat(body.get("requestId").asText()).isNotBlank();
  }

  @Test
  void responseStatusExceptionKeepsItsStatus() throws Exception {

    MockServerWebExchange exchange =
        MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/hangman/games").build());

    handler
        .handle(exchange, new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "down"))
        .block();

    assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    JsonNode body = problemBody(exchange);
    assertThat(body.get("type").asText()).isEqualTo("/errors/service-unavailable");
    assertThat(body.get("detail").asText())
        .isEqualTo("A required service is unavailable. Please try again later.");
  }

  @Test
  void responseStatus404ReturnsGenericDetail() throws Exception {

    MockServerWebExchange exchange =
        MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/nope").build());

    handler
        .handle(
            exchange,
            new ResponseStatusException(
                HttpStatus.NOT_FOUND, "No static resource api/v1/nope for request '/api/v1/nope'"))
        .block();

    assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    JsonNode body = problemBody(exchange);
    assertThat(body.get("detail").asText()).isEqualTo("No route exists for this path.");
  }

  @Test
  void unexpectedFailureReturns500WithoutCauseDetail() throws Exception {

    MockServerWebExchange exchange =
        MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/hangman/games").build());

    handler.handle(exchange, new RuntimeException("secret internals")).block();

    assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    JsonNode body = problemBody(exchange);
    assertThat(body.get("type").asText()).isEqualTo("/errors/internal-error");
    assertThat(body.get("detail").asText()).doesNotContain("secret internals");
  }

  private static JsonNode problemBody(MockServerWebExchange exchange) throws Exception {

    ServerHttpResponse response = exchange.getResponse();
    assertThat(response.getHeaders().getContentType().toString())
        .startsWith("application/problem+json");
    String body =
        ((org.springframework.mock.http.server.reactive.MockServerHttpResponse) response)
            .getBodyAsString()
            .block();
    return problemDetailMapper().readTree(body);
  }

  private static ObjectMapper problemDetailMapper() {

    ObjectMapper mapper = new ObjectMapper();
    mapper.addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class);
    return mapper;
  }
}
