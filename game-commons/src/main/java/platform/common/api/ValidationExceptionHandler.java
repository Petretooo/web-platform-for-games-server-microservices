package platform.common.api;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.Comparator;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Maps Bean Validation failures to HTTP 400 with field-level errors
 * (API-01). Covers {@code @RequestBody} validation
 * ({@link MethodArgumentNotValidException}) and {@code @Validated}
 * parameter validation ({@link ConstraintViolationException}).
 * Registered as a bean by {@link ValidationExceptionAutoConfiguration};
 * security-service, which does not depend on game-commons, carries an
 * identical local copy.
 */
@RestControllerAdvice
public class ValidationExceptionHandler {

  /**
   * Builds the 400 response for a failed {@code @RequestBody} validation,
   * one field error per violated constraint, sorted by field name.
   *
   * @param exception the validation failure carrying the binding result
   * @return the 400 response with the field-level errors
   */
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ValidationErrorResponse> handleBodyValidation(
      MethodArgumentNotValidException exception) {

    List<ValidationErrorResponse.FieldError> fieldErrors =
        exception.getBindingResult().getFieldErrors().stream()
            .map(fieldError ->
                new ValidationErrorResponse.FieldError(
                    fieldError.getField(), fieldError.getDefaultMessage()))
            .sorted(Comparator.comparing(ValidationErrorResponse.FieldError::field))
            .toList();

    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(new ValidationErrorResponse(400, "Validation failed", fieldErrors));
  }

  /**
   * Builds the 400 response for a failed {@code @Validated} parameter
   * validation, one field error per violated constraint, sorted by field
   * name.
   *
   * @param exception the validation failure carrying the violations
   * @return the 400 response with the field-level errors
   */
  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<ValidationErrorResponse> handleParameterValidation(
      ConstraintViolationException exception) {

    List<ValidationErrorResponse.FieldError> fieldErrors =
        exception.getConstraintViolations().stream()
            .map(violation ->
                new ValidationErrorResponse.FieldError(
                    leafField(violation), violation.getMessage()))
            .sorted(Comparator.comparing(ValidationErrorResponse.FieldError::field))
            .toList();

    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(new ValidationErrorResponse(400, "Validation failed", fieldErrors));
  }

  private static String leafField(ConstraintViolation<?> violation) {

    String path = violation.getPropertyPath().toString();
    int lastDot = path.lastIndexOf('.');
    return lastDot >= 0 ? path.substring(lastDot + 1) : path;
  }
}
