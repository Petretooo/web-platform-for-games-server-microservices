package com.platform.userservice.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

/**
 * Enables {@code @PreAuthorize} method security (SEC-12): admin actions on the user API are
 * guarded by the roles claim bound by {@link com.platform.common.security.JwtAuthFilter}. The
 * gateway remains the first line of defence; this is the authoritative check at the service.
 */
@Configuration
@EnableMethodSecurity
public class MethodSecurityConfig {}
