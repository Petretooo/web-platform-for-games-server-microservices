package com.platform.gateway.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.util.UUID;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * The gateway's share of the platform error model (API-02): an RFC
 * 7807 {@link ProblemDetail} with a stable {@code type} URI, the HTTP
 * {@code status}, a short {@code title}, a safe {@code detail} (never
 * an internal cause), the request {@code instance} path and a
 * {@code requestId} extension. Mirrors the shared factory in
 * game-commons; the gateway is reactive and does not depend on it.
 */
public final class GatewayProblemDetails {

  /** Header carrying the request id on every response. */
  public static final String REQUEST_ID_HEADER = "X-Request-Id";

  /** Exchange attribute holding the request id for the current exchange. */
  public static final String REQUEST_ID_ATTRIBUTE =
      GatewayProblemDetails.class.getName() + ".REQUEST_ID";

  /** Base of every error {@code type} URI, e.g. {@code /errors/not-found}. */
  public static final String TYPE_BASE = "/errors/";

  private GatewayProblemDetails() {}

  /**
   * Builds a problem for the given status and error slug.
   *
   * @param status the HTTP status of the problem
   * @param slug the error slug appended to {@link #TYPE_BASE}
   * @param title the short human summary of the problem
   * @param detail the safe, client-facing explanation
   * @param exchange the exchange the problem answers
   * @return the problem
   */
  public static ProblemDetail of(
      HttpStatus status, String slug, String title, String detail, ServerWebExchange exchange) {

    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setTitle(title);
    problem.setType(URI.create(TYPE_BASE + slug));
    problem.setInstance(URI.create(exchange.getRequest().getURI().getRawPath()));
    problem.setProperty("requestId", requestId(exchange));
    return problem;
  }

  /**
   * Builds a problem from a status code, deriving the slug and title
   * from the status itself.
   *
   * @param statusCode the HTTP status of the problem
   * @param detail the safe, client-facing explanation
   * @param exchange the exchange the problem answers
   * @return the problem
   */
  public static ProblemDetail of(
      HttpStatusCode statusCode, String detail, ServerWebExchange exchange) {

    HttpStatus status = HttpStatus.resolve(statusCode.value());
    if (status == null) {
      status = HttpStatus.INTERNAL_SERVER_ERROR;
    }
    return of(status, slugFor(status), status.getReasonPhrase(), detail, exchange);
  }

  /**
   * The error slug for a status, used as the {@code type} suffix.
   *
   * @param status the HTTP status
   * @return the slug, e.g. {@code not-found}
   */
  public static String slugFor(HttpStatus status) {

    return switch (status) {
      case BAD_REQUEST -> "bad-request";
      case UNAUTHORIZED -> "unauthorized";
      case FORBIDDEN -> "forbidden";
      case NOT_FOUND -> "not-found";
      case METHOD_NOT_ALLOWED -> "method-not-allowed";
      case CONFLICT -> "conflict";
      case UNSUPPORTED_MEDIA_TYPE -> "unsupported-media-type";
      case SERVICE_UNAVAILABLE, BAD_GATEWAY, GATEWAY_TIMEOUT -> "service-unavailable";
      case INTERNAL_SERVER_ERROR -> "internal-error";
      default -> "error";
    };
  }

  /**
   * The request id for the current exchange: the one
   * {@link RequestIdGlobalFilter} assigned, or a fresh UUID when the
   * filter did not run (defensive fallback).
   *
   * @param exchange the current exchange
   * @return the request id
   */
  public static String requestId(ServerWebExchange exchange) {

    Object assigned = exchange.getAttributes().get(REQUEST_ID_ATTRIBUTE);
    if (assigned instanceof String id && !id.isBlank()) {
      return id;
    }
    return UUID.randomUUID().toString();
  }

  /**
   * Writes the problem as the exchange response with
   * {@code application/problem+json}.
   *
   * @param exchange the exchange to answer
   * @param problem the problem to write
   * @param objectMapper the JSON serializer
   * @return a completion signal for the response
   */
  public static Mono<Void> write(
      ServerWebExchange exchange, ProblemDetail problem, ObjectMapper objectMapper) {

    ServerHttpResponse response = exchange.getResponse();
    response.setStatusCode(HttpStatus.resolve(problem.getStatus()));
    response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
    java.util.Map<String, Object> properties = problem.getProperties();
    response
        .getHeaders()
        .set(
            REQUEST_ID_HEADER,
            String.valueOf(properties == null ? null : properties.get("requestId")));
    byte[] body;
    try {
      body = objectMapper.writeValueAsBytes(problem);
    } catch (com.fasterxml.jackson.core.JsonProcessingException serializationFailure) {
      return Mono.error(serializationFailure);
    }
    DataBuffer buffer = response.bufferFactory().wrap(body);
    return response.writeWith(Mono.just(buffer));
  }
}
