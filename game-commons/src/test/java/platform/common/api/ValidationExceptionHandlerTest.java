package platform.common.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

/**
 * Unit tests for {@link ValidationExceptionHandler}: body and parameter
 * validation failures become 400 responses with field-level errors,
 * sorted by field name.
 */
class ValidationExceptionHandlerTest {

  private final ValidationExceptionHandler handler = new ValidationExceptionHandler();

  @Test
  void bodyValidationReturnsFieldLevelErrorsSortedByField() {

    BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "form");
    bindingResult.addError(new FieldError("form", "username", "must not be blank"));
    bindingResult.addError(new FieldError("form", "email", "must be a well-formed email address"));
    MethodArgumentNotValidException exception =
        new MethodArgumentNotValidException(null, bindingResult);

    ResponseEntity<ValidationErrorResponse> response = handler.handleBodyValidation(exception);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    ValidationErrorResponse body = response.getBody();
    assertThat(body.status()).isEqualTo(400);
    assertThat(body.error()).isEqualTo("Validation failed");
    assertThat(body.fieldErrors())
        .containsExactly(
            new ValidationErrorResponse.FieldError("email", "must be a well-formed email address"),
            new ValidationErrorResponse.FieldError("username", "must not be blank"));
  }

  @Test
  void parameterValidationReturnsLeafFieldErrors() {

    ConstraintViolation<?> violation = mock(ConstraintViolation.class);
    jakarta.validation.Path path = mock(jakarta.validation.Path.class);
    when(path.toString()).thenReturn("makeTry.letter");
    when(violation.getPropertyPath()).thenReturn(path);
    when(violation.getMessage()).thenReturn("size must be between 1 and 1");
    ConstraintViolationException exception =
        new ConstraintViolationException("validation failed", Set.of(violation));

    ResponseEntity<ValidationErrorResponse> response = handler.handleParameterValidation(exception);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(response.getBody().fieldErrors())
        .containsExactly(
            new ValidationErrorResponse.FieldError("letter", "size must be between 1 and 1"));
  }

  @Test
  void handlerIsRegisteredByAutoConfiguration() {

    ValidationExceptionHandler bean =
        new ValidationExceptionAutoConfiguration().validationExceptionHandler();

    assertThat(bean).isNotNull();
  }
}
