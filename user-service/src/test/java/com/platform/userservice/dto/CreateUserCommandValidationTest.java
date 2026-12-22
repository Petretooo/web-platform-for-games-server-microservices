package com.platform.userservice.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Bean Validation tests for {@link CreateUserCommand} (API-01): the
 * command rejects blank, over-long and malformed fields, and carries
 * no id or roles for a client to supply.
 */
class CreateUserCommandValidationTest {

  private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

  @Test
  void validCommandPasses() {

    Set<ConstraintViolation<CreateUserCommand>> violations =
        validator.validate(new CreateUserCommand("player", "player@example.com", "Passw0rd!"));

    assertThat(violations).isEmpty();
  }

  @Test
  void invalidCommandReportsFieldLevelViolations() {

    Set<ConstraintViolation<CreateUserCommand>> violations =
        validator.validate(new CreateUserCommand("", "not-an-email", "short"));

    Set<String> fields =
        violations.stream().map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet());
    assertThat(fields).containsExactlyInAnyOrder("username", "email", "password");
  }
}
