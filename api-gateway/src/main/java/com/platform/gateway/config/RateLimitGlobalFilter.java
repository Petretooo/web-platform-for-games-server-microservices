package com.platform.gateway.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.InetSocketAddress;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Per-IP fixed-window rate limiting (SEC-13): every request is counted against a one-minute
 * quota for its class - credential endpoints, room creation, WebSocket handshakes and general
 * traffic each have their own budget, so a burst on one class cannot starve the others. Quotas
 * are observable on every response via {@code X-RateLimit-Limit}, {@code X-RateLimit-Remaining}
 * and {@code X-RateLimit-Reset} headers; exceeding a quota answers 429 with a {@code ProblemDetail}
 * and a {@code Retry-After} header. In-memory by design - a single gateway instance is the
 * deployment shape; a shared store would be needed only for horizontal scaling. Auth throttling
 * is additionally enforced per IP in security-service (SEC-11); this filter is defense in depth.
 */
@Component
public class RateLimitGlobalFilter implements GlobalFilter, Ordered {

  private static final Logger logger = LoggerFactory.getLogger(RateLimitGlobalFilter.class);

  private static final long WINDOW_MILLIS = 60_000L;

  private static final Pattern ROOM_CREATION_PATH = Pattern.compile("^/api/v1/[^/]+/rooms$");

  private static final Pattern WEBSOCKET_PATH = Pattern.compile("^/[^/]*-ws(/|$)");

  private final int authPerMinute;

  private final int roomCreationPerMinute;

  private final int websocketPerMinute;

  private final int generalPerMinute;

  private final Clock clock;

  private final ObjectMapper objectMapper;

  private final Map<String, Window> windows = new ConcurrentHashMap<>();

  @Autowired
  public RateLimitGlobalFilter(
      @Value("${platform.app.rate-limit.auth-per-minute:30}") int authPerMinute,
      @Value("${platform.app.rate-limit.room-creation-per-minute:20}") int roomCreationPerMinute,
      @Value("${platform.app.rate-limit.websocket-per-minute:60}") int websocketPerMinute,
      @Value("${platform.app.rate-limit.general-per-minute:300}") int generalPerMinute,
      ObjectMapper objectMapper) {
    this(
        authPerMinute,
        roomCreationPerMinute,
        websocketPerMinute,
        generalPerMinute,
        Clock.systemUTC(),
        objectMapper);
  }

  RateLimitGlobalFilter(
      int authPerMinute,
      int roomCreationPerMinute,
      int websocketPerMinute,
      int generalPerMinute,
      Clock clock,
      ObjectMapper objectMapper) {
    this.authPerMinute = authPerMinute;
    this.roomCreationPerMinute = roomCreationPerMinute;
    this.websocketPerMinute = websocketPerMinute;
    this.generalPerMinute = generalPerMinute;
    this.clock = clock;
    this.objectMapper = objectMapper;
  }

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {

    String bucket =
        bucketFor(
            exchange.getRequest().getMethod().name(), exchange.getRequest().getURI().getRawPath());
    int limit = limitFor(bucket);
    String key = bucket + ":" + clientIp(exchange);
    long windowStart = clock.millis() / WINDOW_MILLIS;
    Window window =
        windows.compute(
            key,
            (ignored, existing) ->
                existing == null || existing.windowStart != windowStart
                    ? new Window(windowStart)
                    : existing);
    int used = window.count.incrementAndGet();
    long resetEpochSeconds = (windowStart + 1) * WINDOW_MILLIS / 1000L;
    ServerHttpResponse response = exchange.getResponse();
    response.getHeaders().set("X-RateLimit-Limit", String.valueOf(limit));
    response.getHeaders().set("X-RateLimit-Remaining", String.valueOf(Math.max(0, limit - used)));
    response.getHeaders().set("X-RateLimit-Reset", String.valueOf(resetEpochSeconds));
    if (used > limit) {
      long retryAfterSeconds = Math.max(1L, resetEpochSeconds - clock.millis() / 1000L);
      response.getHeaders().set("Retry-After", String.valueOf(retryAfterSeconds));
      if (logger.isWarnEnabled()) {
        logger.warn(
            "Rate limit exceeded for {} on {} ({} per minute)", clientIp(exchange), bucket, limit);
      }
      ProblemDetail problem =
          GatewayProblemDetails.of(
              HttpStatus.TOO_MANY_REQUESTS,
              "rate-limited",
              "Too Many Requests",
              "Rate limit exceeded. Please try again later.",
              exchange);
      return GatewayProblemDetails.write(exchange, problem, objectMapper);
    }
    return chain.filter(exchange);
  }

  @Override
  public int getOrder() {
    return -90;
  }

  private static String bucketFor(String method, String path) {
    if ("POST".equals(method) && path.startsWith("/api/v1/auth/")) {
      return "auth";
    }
    if ("POST".equals(method) && ROOM_CREATION_PATH.matcher(path).matches()) {
      return "room-creation";
    }
    if (WEBSOCKET_PATH.matcher(path).matches()) {
      return "websocket";
    }
    return "general";
  }

  private int limitFor(String bucket) {
    return switch (bucket) {
      case "auth" -> authPerMinute;
      case "room-creation" -> roomCreationPerMinute;
      case "websocket" -> websocketPerMinute;
      default -> generalPerMinute;
    };
  }

  private static String clientIp(ServerWebExchange exchange) {
    InetSocketAddress remoteAddress = exchange.getRequest().getRemoteAddress();
    return remoteAddress != null && remoteAddress.getAddress() != null
        ? remoteAddress.getAddress().getHostAddress()
        : "unknown";
  }

  private static final class Window {
    private final long windowStart;

    private final AtomicInteger count = new AtomicInteger();

    private Window(long windowStart) {
      this.windowStart = windowStart;
    }
  }
}
