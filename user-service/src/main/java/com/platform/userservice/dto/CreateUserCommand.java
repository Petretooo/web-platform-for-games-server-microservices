package com.platform.userservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * The user-creation command accepted by {@code POST /api/v1/users}
 * (API-01). Immutable and Bean-Validated; it carries only the
 * client-chosen identity fields. The id and roles are server-owned:
 * {@code UserServiceImpl} generates the id and assigns
 * {@code ROLE_USER}, ignoring any client-supplied values.
 *
 * @param username unique login name, at most 20 characters
 * @param email unique email address, at most 50 characters
 * @param password the password to store; must already be a BCrypt hash
 *     (security-service encodes it before calling)
 */
public record CreateUserCommand(
    @NotBlank @Size(max = 20) String username,
    @NotBlank @Size(max = 50) @Email String email,
    @NotBlank @Size(min = 8, max = 100) String password) {}
