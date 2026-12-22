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
    if (DEV_JWT_SECRET.equals(environment.getProperty("platform.app.jwtSecret"))) {
      insecure = append(insecure, "platform.app.jwtSecret (JWT_SECRET)");
    }
    if (DEV_INTERNAL_SECRET.equals(environment.getProperty("platform.app.internalServiceSecret"))) {
      insecure = append(insecure, "platform.app.internalServiceSecret (INTERNAL_SERVICE_SECRET)");
    }
    String datasourcePassword = environment.getProperty("spring.datasource.password");
    if (datasourcePassword != null && DEV_DATABASE_PASSWORDS.contains(datasourcePassword)) {
      insecure = append(insecure, "spring.datasource.password (DB_PASSWORD)");
    }
    if (!insecure.isEmpty()) {
      throw new IllegalStateException(
          "Refusing to start in production with committed development secrets: "
              + String.join(", ", insecure)
              + ". Inject real values via environment variables.");
    }
  }

  private static List<String> append(List<String> list, String value) {
    List<String> copy = new java.util.ArrayList<>(list);
    copy.add(value);
    return List.copyOf(copy);
  }
}
