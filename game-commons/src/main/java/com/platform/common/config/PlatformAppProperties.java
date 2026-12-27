package com.platform.common.config;

import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.convert.DurationUnit;

/**
 * Typed view of the shared {@code platform.app.*} configuration (INF-01).
 *
 * <p>Every service binds the same property namespace, but each service's {@code application.yml}
 * only declares the subset it uses; the profile files ({@code application-local.yml},
 * {@code application-compose.yml}, {@code application-test.yml}, {@code application-prod.yml})
 * supply the deployment-specific values. This class is the single documented contract for that
 * namespace: deployment endpoints (Eureka, JDBC, MongoDB, Bolt, Kafka) stay in the native Spring
 * Boot property namespaces and are required environment variables outside the {@code local}
 * profile, while the platform-specific settings below are bound here with real types instead of
 * being read as untyped {@code @Value} strings.
 *
 * <p>Production fail-closed validation lives in {@code SecretStartupValidator} (game-commons
 * security package), which rejects development secrets and host-only endpoints when
 * {@code env} is {@code production}.
 */
@ConfigurationProperties("platform.app")
public class PlatformAppProperties {

  /** Deployment environment: {@code local}, {@code compose}, {@code test} or {@code production}. */
  private String env = "local";

  /** Browser origins allowed to call this service (comma-separated in YAML); never a wildcard. */
  private List<String> allowedOrigins = new ArrayList<>();

  /** Shared platform JWT signing secret. Required; no default outside the local profile. */
  private String jwtSecret;

  /** Token lifetime, expressed in milliseconds in YAML (86400000 = 24h). */
  @DurationUnit(ChronoUnit.MILLIS)
  private Duration jwtExpiration;

  /** Shared internal-service secret for service-to-service calls; empty disables the guard. */
  private String internalServiceSecret = "";

  /** Path patterns guarded by the internal-service secret, when it is set. */
  private List<String> internalGuardPaths = new ArrayList<>();

  /** Outbound HTTP client timeouts for service-to-service calls. */
  private Client client = new Client();

  /** Per-IP fixed-window quotas enforced by the API gateway. */
  private RateLimit rateLimit = new RateLimit();

  public String getEnv() {
    return env;
  }

  public void setEnv(String env) {
    this.env = env;
  }

  public List<String> getAllowedOrigins() {
    return List.copyOf(allowedOrigins);
  }

  public void setAllowedOrigins(List<String> allowedOrigins) {
    this.allowedOrigins = new ArrayList<>(allowedOrigins);
  }

  public String getJwtSecret() {
    return jwtSecret;
  }

  public void setJwtSecret(String jwtSecret) {
    this.jwtSecret = jwtSecret;
  }

  public Duration getJwtExpiration() {
    return jwtExpiration;
  }

  public void setJwtExpiration(Duration jwtExpiration) {
    this.jwtExpiration = jwtExpiration;
  }

  public String getInternalServiceSecret() {
    return internalServiceSecret;
  }

  public void setInternalServiceSecret(String internalServiceSecret) {
    this.internalServiceSecret = internalServiceSecret;
  }

  public List<String> getInternalGuardPaths() {
    return List.copyOf(internalGuardPaths);
  }

  public void setInternalGuardPaths(List<String> internalGuardPaths) {
    this.internalGuardPaths = new ArrayList<>(internalGuardPaths);
  }

  public Client getClient() {
    return client;
  }

  public void setClient(Client client) {
    this.client = new Client(client);
  }

  public RateLimit getRateLimit() {
    return rateLimit;
  }

  public void setRateLimit(RateLimit rateLimit) {
    this.rateLimit = new RateLimit(rateLimit);
  }

  /** Outbound HTTP client timeouts. */
  public static class Client {

    private Duration connectTimeout = Duration.ofSeconds(2);

    private Duration readTimeout = Duration.ofSeconds(5);

    Client() {}

    Client(Client other) {
      this.connectTimeout = other.connectTimeout;
      this.readTimeout = other.readTimeout;
    }

    public Duration getConnectTimeout() {
      return connectTimeout;
    }

    public void setConnectTimeout(Duration connectTimeout) {
      this.connectTimeout = connectTimeout;
    }

    public Duration getReadTimeout() {
      return readTimeout;
    }

    public void setReadTimeout(Duration readTimeout) {
      this.readTimeout = readTimeout;
    }
  }

  /** Per-IP fixed-window quotas (requests per minute) enforced by the API gateway. */
  public static class RateLimit {

    private int authPerMinute = 30;

    private int roomCreationPerMinute = 20;

    private int websocketPerMinute = 60;

    private int generalPerMinute = 300;

    RateLimit() {}

    RateLimit(RateLimit other) {
      this.authPerMinute = other.authPerMinute;
      this.roomCreationPerMinute = other.roomCreationPerMinute;
      this.websocketPerMinute = other.websocketPerMinute;
      this.generalPerMinute = other.generalPerMinute;
    }

    public int getAuthPerMinute() {
      return authPerMinute;
    }

    public void setAuthPerMinute(int authPerMinute) {
      this.authPerMinute = authPerMinute;
    }

    public int getRoomCreationPerMinute() {
      return roomCreationPerMinute;
    }

    public void setRoomCreationPerMinute(int roomCreationPerMinute) {
      this.roomCreationPerMinute = roomCreationPerMinute;
    }

    public int getWebsocketPerMinute() {
      return websocketPerMinute;
    }

    public void setWebsocketPerMinute(int websocketPerMinute) {
      this.websocketPerMinute = websocketPerMinute;
    }

    public int getGeneralPerMinute() {
      return generalPerMinute;
    }

    public void setGeneralPerMinute(int generalPerMinute) {
      this.generalPerMinute = generalPerMinute;
    }
  }
}
