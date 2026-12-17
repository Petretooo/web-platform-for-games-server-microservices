package platform.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * Integration tests for {@link JwtHandshakeAutoConfiguration}: the shared handshake security must
 * wire itself into every service that declares the signing-secret property, must fail startup on a
 * blank secret, and must stay out of the way when a service defines its own interceptor.
 */
public class JwtHandshakeAutoConfigurationTest {

  /**
   * HMAC secret proving the auto-configured beans are wired from the configured property.
   */
  private static final String SECRET =
      "n4VTUMtDkF8yz4VWAvUaN31PDls8nrm0MbtmxAIBaA2MZWE3h2BtYpNnMuebUv8Agxs0q0ga5IE1JKNZvfeuZA";

  /**
   * The signing-secret property set to a valid test secret — the setting every STOMP service
   * declares to switch the shared security on.
   */
  private static final String VALID_SECRET_SETTING =
      JwtHandshakeAutoConfiguration.JWT_SECRET_PROPERTY + "=" + SECRET;

  /**
   * Property setting that supplies an empty secret, which must fail context startup.
   */
  private static final String BLANK_SECRET_SETTING =
      JwtHandshakeAutoConfiguration.JWT_SECRET_PROPERTY + "=";

  /**
   * Runner that starts a minimal context containing only the auto-configuration under test.
   */
  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(JwtHandshakeAutoConfiguration.class));

  @Test
  void testBeansCreatedWhenSecretPropertyPresent() {

    contextRunner
        .withPropertyValues(VALID_SECRET_SETTING)
        .run(
            context -> {
              assertThat(context).hasSingleBean(JwtTokenValidator.class);
              assertThat(context).hasSingleBean(JwtHandshakeInterceptor.class);
            });
  }

  @Test
  void testStartupFailsWhenSecretBlank() {

    contextRunner
        .withPropertyValues(BLANK_SECRET_SETTING)
        .run(
            context -> {
              assertThat(context).hasFailed();
              Throwable startupFailure = context.getStartupFailure();
              assertThat(startupFailure).hasRootCauseInstanceOf(IllegalArgumentException.class);
            });
  }

  @Test
  void testAutoConfigurationBacksOffForServiceDefinedInterceptor() {

    JwtTokenValidator serviceDefinedValidator = new JwtTokenValidator(SECRET);
    contextRunner
        .withPropertyValues(VALID_SECRET_SETTING)
        .withBean(
            JwtHandshakeInterceptor.class,
            () -> new JwtHandshakeInterceptor(serviceDefinedValidator))
        .run(context -> assertThat(context).hasSingleBean(JwtHandshakeInterceptor.class));
  }

  @Test
  void testNoBeansWhenSecretPropertyAbsent() {

    contextRunner.run(
        context -> {
          assertThat(context).doesNotHaveBean(JwtTokenValidator.class);
          assertThat(context).doesNotHaveBean(JwtHandshakeInterceptor.class);
        });
  }
}
