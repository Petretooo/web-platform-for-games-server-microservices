package com.platform.common.security;

import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;

/**
 * Production fail-closed guard (SEC-05): when {@code platform.app.env} is {@code production},
 * startup fails if any credential still carries a committed development default. Local runs
 * (the default) keep the reproducible defaults; real deployments must inject real secrets via
 * environment variables.
 */
public class SecretStartupValidator implements ApplicationRunner {

  /**
   * The committed development JWT secret; must be overridden in production.
   */
  public static final String DEV_JWT_SECRET =
      "n4VTUMtDkF8yz4VWAvUaN31PDls8nrm0MbtmxAIBaA2MZWE3h2BtYpNnMuebUv8Agxs0q0ga5IE1JKNZvfeuZA";

  /**
   * The committed development internal-service secret; must be overridden in production.
   */
  public static final String DEV_INTERNAL_SECRET = "dev-internal-secret-change-me";

  /**
   * The committed development database passwords; must be overridden in production.
   */
  public static final List<String> DEV_DATABASE_PASSWORDS = List.of("root", "rootpass");

  private final Environment environment;

  public SecretStartupValidator(Environment environment) {
    this.environment = environment;
  }

  @Override
  public void run(ApplicationArguments args) {
    validate();
  }

  void validate() {
    if (!"production".equalsIgnoreCase(environment.getProperty("platform.app.env", "local"))) {
      return;
    }
    List<String> insecure = List.of();
    String jwtSecret = environment.getProperty("platform.app.jwtSecret");
    if (jwtSecret == null || jwtSecret.isBlank() || DEV_JWT_SECRET.equals(jwtSecret)) {
      insecure = append(insecure, "platform.app.jwtSecret (JWT_SECRET)");
    }
    // An empty internal secret means the guard is disabled for this service (not every
    // service uses it); only the committed development value is rejected here.
    if (DEV_INTERNAL_SECRET.equals(environment.getProperty("platform.app.internalServiceSecret"))) {
      insecure = append(insecure, "platform.app.internalServiceSecret (INTERNAL_SERVICE_SECRET)");
    }
    String datasourcePassword = environment.getProperty("spring.datasource.password");
    if (datasourcePassword != null && DEV_DATABASE_PASSWORDS.contains(datasourcePassword)) {
      insecure = append(insecure, "spring.datasource.password (DB_PASSWORD)");
    }
    // INF-01: production must not depend on host-only endpoints. The prod profile already
    // requires every endpoint as an environment variable; this guard catches values that
    // resolve to localhost/127.0.0.1/host.docker.internal through any other route.
    insecure = rejectHostOnly(insecure, "platform.app.allowed-origins", "PLATFORM_ALLOWED_ORIGINS");
    insecure =
        rejectHostOnly(insecure, "eureka.client.service-url.defaultZone", "EUREKA_SERVICE_URL");
    insecure = rejectHostOnly(insecure, "eureka.instance.hostname", "APPLICATION_DOMAIN");
    insecure =
        rejectHostOnly(insecure, "spring.kafka.bootstrap-servers", "KAFKA_BOOTSTRAP_SERVERS");
    insecure = rejectHostOnly(insecure, "spring.datasource.url", "the *_DB_URL variable");
    insecure = rejectHostOnly(insecure, "spring.data.mongodb.uri", "MONGODB_URI");
    insecure = rejectHostOnly(insecure, "spring.neo4j.uri", "NEO4J_URI");
    if (!insecure.isEmpty()) {
      throw new IllegalStateException(
          "Refusing to start in production with committed development secrets or host-only "
              + "configuration: "
              + String.join(", ", insecure)
              + ". Inject real values via environment variables.");
    }
  }

  private List<String> rejectHostOnly(List<String> problems, String property, String source) {
    String value = environment.getProperty(property);
    if (value == null || value.isBlank()) {
      return problems;
    }
    String lower = value.toLowerCase(java.util.Locale.ROOT);
    // "127." covers the whole loopback /8 (127.0.0.0-127.255.255.255).
    if (lower.contains("localhost")
        || lower.contains("127.")
        || lower.contains("host.docker.internal")) {
      return append(problems, property + " (" + source + ") is host-only: " + value);
    }
    return problems;
  }

  private static List<String> append(List<String> list, String value) {
    List<String> copy = new java.util.ArrayList<>(list);
    copy.add(value);
    return List.copyOf(copy);
  }
}
