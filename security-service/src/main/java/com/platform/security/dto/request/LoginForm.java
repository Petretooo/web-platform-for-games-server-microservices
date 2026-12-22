package com.platform.security.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * The sign-in command: the username and the plain password typed at the
 * login form. Immutable and Bean-Validated (API-01); invalid payloads
 * are rejected with field-level errors before authentication runs.
 *
 * @param username the username typed at the login form
 * @param password the plain password typed at the login form
 */
public record LoginForm(
    @NotBlank @Size(max = 20) String username,
    @NotBlank @Size(min = 8, max = 100) String password) {}
