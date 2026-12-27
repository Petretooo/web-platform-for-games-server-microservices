package com.platform.common.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.core.env.Environment;

/**
 * Tests for {@link SecretStartupValidator}: production refuses committed development secrets,
 * real injected secrets pass, and local runs keep the reproducible defaults.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SecretStartupValidatorTest {

  @Mock private Environment environment;

  @Test
  void productionWithDevJwtSecretFailsStartup() {
    when(environment.getProperty("platform.app.env", "local")).thenReturn("production");
    when(environment.getProperty("platform.app.jwtSecret"))
        .thenReturn(SecretStartupValidator.DEV_JWT_SECRET);

    assertThrows(
        IllegalStateException.class, () -> new SecretStartupValidator(environment).validate());
  }

  @Test
  void productionWithDevInternalSecretFailsStartup() {
    when(environment.getProperty("platform.app.env", "local")).thenReturn("production");
    when(environment.getProperty("platform.app.internalServiceSecret"))
        .thenReturn(SecretStartupValidator.DEV_INTERNAL_SECRET);

    assertThrows(
        IllegalStateException.class, () -> new SecretStartupValidator(environment).validate());
  }

  @Test
  void productionWithDevDatabasePasswordFailsStartup() {
    when(environment.getProperty("platform.app.env", "local")).thenReturn("production");
    when(environment.getProperty("spring.datasource.password")).thenReturn("root");

    assertThrows(
        IllegalStateException.class, () -> new SecretStartupValidator(environment).validate());
  }

  @Test
  void productionWithInjectedSecretsPasses() {
    when(environment.getProperty("platform.app.env", "local")).thenReturn("production");
    when(environment.getProperty("platform.app.jwtSecret")).thenReturn("real-secret");
    when(environment.getProperty("platform.app.internalServiceSecret")).thenReturn("real-internal");
    when(environment.getProperty("spring.datasource.password")).thenReturn("real-db-password");

    assertDoesNotThrow(() -> new SecretStartupValidator(environment).validate());
  }

  @Test
  void productionWithBlankJwtSecretFailsStartup() {
    when(environment.getProperty("platform.app.env", "local")).thenReturn("production");
    when(environment.getProperty("platform.app.jwtSecret")).thenReturn("");

    assertThrows(
        IllegalStateException.class, () -> new SecretStartupValidator(environment).validate());
  }

  @Test
  void productionWithLocalhostAllowedOriginFailsStartup() {
    when(environment.getProperty("platform.app.env", "local")).thenReturn("production");
    when(environment.getProperty("platform.app.jwtSecret")).thenReturn("real-secret");
    when(environment.getProperty("platform.app.allowed-origins"))
        .thenReturn("http://localhost:3000");

    assertThrows(
        IllegalStateException.class, () -> new SecretStartupValidator(environment).validate());
  }

  @Test
  void productionWithLocalhostEurekaFailsStartup() {
    when(environment.getProperty("platform.app.env", "local")).thenReturn("production");
    when(environment.getProperty("platform.app.jwtSecret")).thenReturn("real-secret");
    when(environment.getProperty("eureka.client.service-url.defaultZone"))
        .thenReturn("http://localhost:8761/eureka");

    assertThrows(
        IllegalStateException.class, () -> new SecretStartupValidator(environment).validate());
  }

  @Test
  void productionWithRealEndpointsPasses() {
    when(environment.getProperty("platform.app.env", "local")).thenReturn("production");
    when(environment.getProperty("platform.app.jwtSecret")).thenReturn("real-secret");
    when(environment.getProperty("platform.app.allowed-origins"))
        .thenReturn("https://games.example.com");
    when(environment.getProperty("eureka.client.service-url.defaultZone"))
        .thenReturn("http://eureka-server:8761/eureka");
    when(environment.getProperty("spring.kafka.bootstrap-servers")).thenReturn("kafka:9092");
    when(environment.getProperty("spring.datasource.url"))
        .thenReturn("jdbc:mysql://mysql:3306/app");
    when(environment.getProperty("spring.data.mongodb.uri"))
        .thenReturn("mongodb://mongo:27017/webplatformchat");
    when(environment.getProperty("spring.neo4j.uri")).thenReturn("bolt://neo4j:7687");

    assertDoesNotThrow(() -> new SecretStartupValidator(environment).validate());
  }

  @Test
  void localWithDevSecretsPasses() {
    when(environment.getProperty("platform.app.env", "local")).thenReturn("local");
    when(environment.getProperty("platform.app.jwtSecret"))
        .thenReturn(SecretStartupValidator.DEV_JWT_SECRET);

    assertDoesNotThrow(() -> new SecretStartupValidator(environment).validate());
  }
}
