package com.platform.security.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link AuthRateLimiter}: per-IP fixed windows, independent login/signup budgets, and
 * reset when the window rolls over.
 */
class AuthRateLimiterTest {

  @Test
  void loginAttemptsBeyondTheLimitAreRejected() {
    AuthRateLimiter limiter = new AuthRateLimiter(2, 1, Clock.systemUTC());

    assertTrue(limiter.tryLogin("10.0.0.1"));
    assertTrue(limiter.tryLogin("10.0.0.1"));
    assertFalse(limiter.tryLogin("10.0.0.1"));
    // A different client IP has its own budget.
    assertTrue(limiter.tryLogin("10.0.0.2"));
  }

  @Test
  void signupBudgetIsIndependentFromLogin() {
    AuthRateLimiter limiter = new AuthRateLimiter(10, 1, Clock.systemUTC());

    assertTrue(limiter.trySignup("10.0.0.1"));
    assertFalse(limiter.trySignup("10.0.0.1"));
    assertTrue(limiter.tryLogin("10.0.0.1"));
  }

  @Test
  void windowRollsOverAfterOneMinute() {
    MutableClock clock = new MutableClock(Instant.parse("2026-12-23T12:00:00Z"));
    AuthRateLimiter limiter = new AuthRateLimiter(1, 1, clock);

    assertTrue(limiter.tryLogin("10.0.0.1"));
    assertFalse(limiter.tryLogin("10.0.0.1"));

    clock.advanceSeconds(61);

    assertTrue(limiter.tryLogin("10.0.0.1"));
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
    public ZoneOffset getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(java.time.ZoneId zone) {
      return this;
    }
  }
}
