package com.platform.gateway.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.support.NotFoundException;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;

/**
 * The gateway's global error handler (API-02): every failure that
 * escapes routing — unknown paths, unavailable upstreams, unexpected
 * errors — becomes a standardized {@link ProblemDetail} instead of
 * Spring's default error body. Registered ahead of Spring Boot's
 * default handler by {@link GatewayConfig}.
 */
@Component
public class GatewayErrorHandler implements WebExceptionHandler, Ordered {

  private static final Logger logger = LoggerFactory.getLogger(GatewayErrorHandler.class);

  private final ObjectMapper objectMapper;

  /**
   * Constructs the handler over the JSON serializer.
   *
   * @param objectMapper the JSON serializer
   */
  public GatewayErrorHandler(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  @Override
  public Mono<Void> handle(ServerWebExchange exchange, Throwable exception) {

    ServerHttpResponse response = exchange.getResponse();
    if (response.isCommitted()) {
      return Mono.error(exception);
    }

    ProblemDetail problem = problemFor(exception, exchange);
    if (logger.isWarnEnabled()) {
      logger.warn(
          "Gateway error {} on {}: {}",
          problem.getStatus(),
          exchange.getRequest().getURI().getRawPath(),
          exception.getMessage());
    }
    return GatewayProblemDetails.write(exchange, problem, objectMapper);
  }

  @Override
  public int getOrder() {

    return Ordered.HIGHEST_PRECEDENCE;
  }

  private static ProblemDetail problemFor(Throwable exception, ServerWebExchange exchange) {

    if (exception instanceof ResponseStatusException statusException) {
      HttpStatus status = HttpStatus.resolve(statusException.getStatusCode().value());
      if (status == HttpStatus.NOT_FOUND) {
        return GatewayProblemDetails.of(
            HttpStatus.NOT_FOUND, "No route exists for this path.", exchange);
      }
      if (status == HttpStatus.SERVICE_UNAVAILABLE
          || status == HttpStatus.BAD_GATEWAY
          || status == HttpStatus.GATEWAY_TIMEOUT) {
        return GatewayProblemDetails.of(
            status, "A required service is unavailable. Please try again later.", exchange);
      }
      String reason = statusException.getReason();
      return GatewayProblemDetails.of(
          statusException.getStatusCode(),
          reason != null && !reason.isBlank() ? reason : status.getReasonPhrase(),
          exchange);
    }
    if (exception instanceof NotFoundException) {
      return GatewayProblemDetails.of(
          HttpStatus.NOT_FOUND, "No route exists for this path.", exchange);
    }
    logger.error("Unexpected gateway error", exception);
    return GatewayProblemDetails.of(
        HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred.", exchange);
  }
}
