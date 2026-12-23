package com.platform.gateway.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.InetSocketAddress;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Tests for {@link RateLimitGlobalFilter} (SEC-13): per-IP fixed-window quotas per request
 * class, observable {@code X-RateLimit-*} headers, controlled 429s on bursts, and window
 * rollover.
 */
class RateLimitGlobalFilterTest {

  private static final ObjectMapper MAPPER = new ObjectMapper();

  @Test
  void legitimateRequestPassesWithQuotaHeaders() {

    RateLimitGlobalFilter filter =
        newFilter(new MutableClock(Instant.parse("2026-12-23T12:00:00Z")));
    AtomicBoolean chainCalled = new AtomicBoolean();

    MockServerWebExchange exchange = exchange(HttpMethod.GET, "/api/v1/statistics", "10.0.0.1");
    filter.filter(exchange, recordingChain(chainCalled)).block();

    assertThat(chainCalled).isTrue();
    assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(exchange.getResponse().getHeaders().getFirst("X-RateLimit-Limit")).isEqualTo("3");
    assertThat(exchange.getResponse().getHeaders().getFirst("X-RateLimit-Remaining"))
        .isEqualTo("2");
    assertThat(exchange.getResponse().getHeaders().getFirst("X-RateLimit-Reset")).isNotBlank();
  }

  @Test
  void burstBeyondTheGeneralLimitReturns429WithRetryAfter() throws Exception {

    RateLimitGlobalFilter filter =
        newFilter(new MutableClock(Instant.parse("2026-12-23T12:00:00Z")));
    AtomicBoolean chainCalled = new AtomicBoolean();

    for (int i = 0; i < 3; i++) {
      filter
          .filter(
              exchange(HttpMethod.GET, "/api/v1/statistics", "10.0.0.1"),
              recordingChain(chainCalled))
          .block();
    }

    MockServerWebExchange overLimit = exchange(HttpMethod.GET, "/api/v1/statistics", "10.0.0.1");
    filter.filter(overLimit, recordingChain(chainCalled)).block();

    assertThat(overLimit.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    assertThat(overLimit.getResponse().getHeaders().getFirst("Retry-After")).isNotBlank();
    assertThat(overLimit.getResponse().getHeaders().getFirst("X-RateLimit-Remaining"))
        .isEqualTo("0");
    JsonNode body = MAPPER.readTree(overLimit.getResponse().getBodyAsString().block());
    assertThat(body.get("type").asText()).isEqualTo("/errors/rate-limited");
    assertThat(body.get("status").asInt()).isEqualTo(429);
  }

  @Test
  void authBucketIsSeparateFromGeneralTraffic() {

    RateLimitGlobalFilter filter =
        newFilter(new MutableClock(Instant.parse("2026-12-23T12:00:00Z")));
    AtomicBoolean chainCalled = new AtomicBoolean();

    for (int i = 0; i < 2; i++) {
      filter
          .filter(
              exchange(HttpMethod.POST, "/api/v1/auth/tokens", "10.0.0.1"),
              recordingChain(chainCalled))
          .block();
    }
    MockServerWebExchange thirdAuth = exchange(HttpMethod.POST, "/api/v1/auth/tokens", "10.0.0.1");
    filter.filter(thirdAuth, recordingChain(chainCalled)).block();
    assertThat(thirdAuth.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);

    MockServerWebExchange general = exchange(HttpMethod.GET, "/api/v1/statistics", "10.0.0.1");
    filter.filter(general, recordingChain(chainCalled)).block();
    assertThat(general.getResponse().getStatusCode()).isEqualTo(HttpStatus.OK);
  }

  @Test
  void roomCreationBucketIsSeparateFromGeneralTraffic() {

    RateLimitGlobalFilter filter =
        newFilter(new MutableClock(Instant.parse("2026-12-23T12:00:00Z")));
    AtomicBoolean chainCalled = new AtomicBoolean();

    for (int i = 0; i < 2; i++) {
      filter
          .filter(
              exchange(HttpMethod.POST, "/api/v1/hangman/rooms", "10.0.0.1"),
              recordingChain(chainCalled))
          .block();
    }
    MockServerWebExchange thirdRoom =
        exchange(HttpMethod.POST, "/api/v1/hangman/rooms", "10.0.0.1");
    filter.filter(thirdRoom, recordingChain(chainCalled)).block();
    assertThat(thirdRoom.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);

    MockServerWebExchange general = exchange(HttpMethod.GET, "/api/v1/statistics", "10.0.0.1");
    filter.filter(general, recordingChain(chainCalled)).block();
    assertThat(general.getResponse().getStatusCode()).isEqualTo(HttpStatus.OK);
  }

  @Test
  void quotaResetsWhenTheWindowRollsOver() {

    MutableClock clock = new MutableClock(Instant.parse("2026-12-23T12:00:00Z"));
    RateLimitGlobalFilter filter = newFilter(clock);
    AtomicBoolean chainCalled = new AtomicBoolean();

    for (int i = 0; i < 3; i++) {
      filter
          .filter(
              exchange(HttpMethod.GET, "/api/v1/statistics", "10.0.0.1"),
              recordingChain(chainCalled))
          .block();
    }
    MockServerWebExchange overLimit = exchange(HttpMethod.GET, "/api/v1/statistics", "10.0.0.1");
    filter.filter(overLimit, recordingChain(chainCalled)).block();
    assertThat(overLimit.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);

    clock.advanceSeconds(61);

    MockServerWebExchange afterReset = exchange(HttpMethod.GET, "/api/v1/statistics", "10.0.0.1");
    filter.filter(afterReset, recordingChain(chainCalled)).block();
    assertThat(afterReset.getResponse().getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(afterReset.getResponse().getHeaders().getFirst("X-RateLimit-Remaining"))
        .isEqualTo("2");
  }

  private static RateLimitGlobalFilter newFilter(Clock clock) {
    // auth 2/min, room creation 2/min, websocket 2/min, general 3/min.
    return new RateLimitGlobalFilter(2, 2, 2, 3, clock, MAPPER);
  }

  private static MockServerWebExchange exchange(HttpMethod method, String path, String ip) {
    return MockServerWebExchange.from(
        MockServerHttpRequest.method(method, path)
            .remoteAddress(new InetSocketAddress(ip, 1234))
            .build());
  }

  private static GatewayFilterChain recordingChain(AtomicBoolean called) {
    return exchange -> {
      called.set(true);
      exchange.getResponse().setStatusCode(HttpStatus.OK);
      return Mono.empty();
    };
  }

  private static final class MutableClock extends Clock {
    private Instant instant;

    private MutableClock(Instant instant) {
      this.instant = instant;
    }

    private void advanceSeconds(long seconds) {
      instant = instant.plusSeconds(seconds);
    }

    @Override
    public Instant instant() {
      return instant;
    }

    @Override
    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }
  }
}
