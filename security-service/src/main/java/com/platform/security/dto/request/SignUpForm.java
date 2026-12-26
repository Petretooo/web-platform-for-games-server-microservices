package com.platform.security.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Set;

/**
 * The sign-up command: the identity chosen at the registration form
 * plus the requested roles. Immutable and Bean-Validated (API-01);
 * invalid payloads are rejected with field-level errors before any
 * user is created. The platform registers the user as ROLE_USER
 * regardless of the requested roles.
 *
 * @param username the username chosen at sign-up; it must be free
 * @param email the email chosen at sign-up
 * @param role the roles requested at sign-up (ignored on registration)
 * @param password the plain password chosen at sign-up; encoded before creation
 */
public record SignUpForm(
    @NotBlank @Size(max = 20) String username,
    @NotBlank @Size(max = 50) @Email String email,
    Set<String> role,
    @NotBlank @Size(min = 10, max = 100) String password) {

  /** Defensive copy: the caller's set must not mutate this immutable command. */
  public SignUpForm {
    role = role == null ? Set.of() : Set.copyOf(role);
  }
}
