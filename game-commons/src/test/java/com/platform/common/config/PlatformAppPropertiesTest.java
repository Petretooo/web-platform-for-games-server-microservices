package com.platform.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

/**
 * INF-01: the shared {@code platform.app.*} namespace binds as typed properties - durations
 * stay durations, quotas stay ints, origins stay a list - instead of untyped {@code @Value}
 * strings.
 */
class PlatformAppPropertiesTest {

  @Test
  void bindsTypedValuesFromProfileStyleProperties() {
    MapConfigurationPropertySource source =
        new MapConfigurationPropertySource(
            java.util.Map.of(
                "platform.app.env",
                "production",
                "platform.app.allowed-origins",
                List.of("https://games.example.com", "https://admin.example.com"),
                "platform.app.jwtSecret",
                "real-secret",
                "platform.app.jwtExpiration",
                86400000,
                "platform.app.client.connect-timeout",
                "3s",
                "platform.app.client.read-timeout",
                "7s",
                "platform.app.rate-limit.auth-per-minute",
                42));

    PlatformAppProperties properties =
        new Binder(source).bind("platform.app", Bindable.of(PlatformAppProperties.class)).get();

    assertThat(properties.getEnv()).isEqualTo("production");
    assertThat(properties.getAllowedOrigins())
        .containsExactly("https://games.example.com", "https://admin.example.com");
    assertThat(properties.getJwtSecret()).isEqualTo("real-secret");
    assertThat(properties.getJwtExpiration()).isEqualTo(Duration.ofMillis(86400000));
    assertThat(properties.getClient().getConnectTimeout()).isEqualTo(Duration.ofSeconds(3));
    assertThat(properties.getClient().getReadTimeout()).isEqualTo(Duration.ofSeconds(7));
    assertThat(properties.getRateLimit().getAuthPerMinute()).isEqualTo(42);
    // Unset quotas keep their documented defaults.
    assertThat(properties.getRateLimit().getGeneralPerMinute()).isEqualTo(300);
  }

  @Test
  void defaultsAreLocalAndEmptyWhenNothingIsBound() {
    PlatformAppProperties properties =
        new Binder()
            .bind("platform.app", Bindable.of(PlatformAppProperties.class))
            .orElseGet(PlatformAppProperties::new);

    assertThat(properties.getEnv()).isEqualTo("local");
    assertThat(properties.getAllowedOrigins()).isEmpty();
    assertThat(properties.getClient().getConnectTimeout()).isEqualTo(Duration.ofSeconds(2));
    assertThat(properties.getClient().getReadTimeout()).isEqualTo(Duration.ofSeconds(5));
  }
}
