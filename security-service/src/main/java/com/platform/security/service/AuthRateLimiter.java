package com.platform.security.service;

import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Fixed-window rate limiting for the credential endpoints (SEC-11): sign-in and sign-up are
 * capped per client IP so credential stuffing and mass registration are throttled without
 * depending on external infrastructure. Windows are one minute; counters reset when the window
 * rolls over. In-memory by design - a single security-service instance is the deployment shape;
 * a shared store would be needed only for horizontal scaling.
 */
@Component
public class AuthRateLimiter {

  private static final long WINDOW_MILLIS = 60_000L;

  private final int loginPerMinute;

  private final int signupPerMinute;

  private final Clock clock;

  private final Map<String, Window> windows = new ConcurrentHashMap<>();

  @Autowired
  public AuthRateLimiter(
      @Value("${platform.app.rate-limit.login-per-minute:10}") int loginPerMinute,
      @Value("${platform.app.rate-limit.signup-per-minute:5}") int signupPerMinute) {
    this(loginPerMinute, signupPerMinute, Clock.systemUTC());
  }

  AuthRateLimiter(int loginPerMinute, int signupPerMinute, Clock clock) {
    this.loginPerMinute = loginPerMinute;
    this.signupPerMinute = signupPerMinute;
    this.clock = clock;
  }

  /**
   * Records one sign-in attempt from the given client IP.
   *
   * @param clientIp the remote address of the request
   * @return true when the attempt is within the limit, false when it must be rejected with 429
   */
  public boolean tryLogin(String clientIp) {
    return tryAcquire("login:" + clientIp, loginPerMinute);
  }

  /**
   * Records one sign-up attempt from the given client IP.
   *
   * @param clientIp the remote address of the request
   * @return true when the attempt is within the limit, false when it must be rejected with 429
   */
  public boolean trySignup(String clientIp) {
    return tryAcquire("signup:" + clientIp, signupPerMinute);
  }

  private boolean tryAcquire(String key, int limit) {
    long windowStart = clock.millis() / WINDOW_MILLIS;
    Window window =
        windows.compute(
            key,
            (ignored, existing) ->
                existing == null || existing.windowStart != windowStart
                    ? new Window(windowStart)
                    : existing);
    return window.count.incrementAndGet() <= limit;
  }

  private static final class Window {
    private final long windowStart;

    private final AtomicInteger count = new AtomicInteger();

    private Window(long windowStart) {
      this.windowStart = windowStart;
    }
  }
}
