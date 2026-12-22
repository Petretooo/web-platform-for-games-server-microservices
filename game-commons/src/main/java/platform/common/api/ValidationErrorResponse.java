package platform.common.api;

import java.util.List;

/**
 * The field-level validation failure body returned with HTTP 400 by
 * {@link ValidationExceptionHandler} (API-01). One entry per violated
 * constraint, sorted by field name, so clients can highlight the exact
 * inputs to fix. API-02 will standardize this onto {@code ProblemDetail};
 * the field-level shape is kept stable until then.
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
