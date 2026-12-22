package com.platform.security.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.security.dto.request.LoginForm;
import com.platform.security.dto.request.SignUpForm;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Bean Validation tests for the auth commands (API-01): invalid
 * payloads are rejected field by field before authentication runs.
 */
class ValidationTest {

  private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

  @Test
  void validLoginFormPasses() {

    Set<ConstraintViolation<LoginForm>> violations =
        validator.validate(new LoginForm("player", "Passw0rd!"));

    assertThat(violations).isEmpty();
  }

  @Test
  void invalidLoginFormReportsFieldLevelViolations() {

    Set<ConstraintViolation<LoginForm>> violations = validator.validate(new LoginForm("", "short"));

    Set<String> fields =
        violations.stream().map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet());
    assertThat(fields).containsExactlyInAnyOrder("username", "password");
  }

  @Test
  void invalidSignUpFormReportsFieldLevelViolations() {

    Set<ConstraintViolation<SignUpForm>> violations =
        validator.validate(new SignUpForm("", "not-an-email", Set.of(), "short"));

    Set<String> fields =
        violations.stream().map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet());
    assertThat(fields).containsExactlyInAnyOrder("username", "email", "password");
  }
}
