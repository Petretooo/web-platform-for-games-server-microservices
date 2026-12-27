package com.platform.common.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * Binds the shared {@code platform.app.*} namespace as typed {@link PlatformAppProperties} in
 * every service that depends on game-commons (INF-01). Services that do not declare a property
 * simply leave the corresponding field at its default; the profile files supply the values each
 * service actually uses.
 */
@AutoConfiguration
@EnableConfigurationProperties(PlatformAppProperties.class)
public class PlatformAppPropertiesAutoConfiguration {}
