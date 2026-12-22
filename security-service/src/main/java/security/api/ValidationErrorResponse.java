package security.api;

import java.util.List;

/**
 * The field-level validation failure body returned with HTTP 400 by
 * {@link ValidationExceptionHandler} (API-01). Identical shape to the
 * shared handler in game-commons, which this service does not depend
 * on. API-02 will standardize this onto {@code ProblemDetail}.
 *
 * @param status HTTP status, always 400
 * @param error short error label, always {@code "Validation failed"}
 * @param fieldErrors one entry per violated constraint
 */
public record ValidationErrorResponse(int status, String error, List<FieldError> fieldErrors) {

  /**
   * One violated constraint on one request field.
   *
   * @param field the request field (body property or parameter name)
   * @param message the constraint message
   */
  public record FieldError(String field, String message) {}
}
