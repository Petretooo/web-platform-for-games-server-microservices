package com.platform.common.api;

import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.PessimisticLockException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * The platform's single REST error model (API-02): every exception
 * escaping a controller becomes an RFC 7807 {@link ProblemDetail}
 * built by {@link ApiProblemDetails} — consistent status, type,
 * detail, instance and requestId, with causes preserved in the server
 * log and never exposed to clients. Registered as a bean by
 * {@link ApiErrorAutoConfiguration}; security-service, which does not
 * depend on game-commons, carries an equivalent local copy.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

  private static final Logger logger = LoggerFactory.getLogger(ApiExceptionHandler.class);

  /**
   * Builds the 400 validation problem for a failed {@code @RequestBody}
   * validation, one field error per violated constraint, sorted by
   * field name.
   *
   * @param exception the validation failure carrying the binding result
   * @param request the request that failed validation
   * @return the 400 problem
   */
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ProblemDetail> handleBodyValidation(
      MethodArgumentNotValidException exception, HttpServletRequest request) {

    List<ApiProblemDetails.FieldError> fieldErrors =
        exception.getBindingResult().getFieldErrors().stream()
            .map(fieldError ->
                new ApiProblemDetails.FieldError(
                    fieldError.getField(), fieldError.getDefaultMessage()))
            .sorted(Comparator.comparing(ApiProblemDetails.FieldError::field))
            .toList();
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(ApiProblemDetails.validation(request, fieldErrors));
  }

  /**
   * Builds the 400 validation problem for a failed {@code @Validated}
   * parameter validation.
   *
   * @param exception the validation failure carrying the violations
   * @param request the request that failed validation
   * @return the 400 problem
   */
  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<ProblemDetail> handleParameterValidation(
      ConstraintViolationException exception, HttpServletRequest request) {

    List<ApiProblemDetails.FieldError> fieldErrors =
        exception.getConstraintViolations().stream()
            .map(violation ->
                new ApiProblemDetails.FieldError(leafField(violation), violation.getMessage()))
            .sorted(Comparator.comparing(ApiProblemDetails.FieldError::field))
            .toList();
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(ApiProblemDetails.validation(request, fieldErrors));
  }

  /**
   * Builds the 400 problem for a request body that cannot be read.
   *
   * @param exception the unreadable-body failure
   * @param request the request whose body could not be read
   * @return the 400 problem
   */
  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ProblemDetail> handleUnreadableBody(
      HttpMessageNotReadableException exception, HttpServletRequest request) {

    logger.debug("Unreadable request body", exception);
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(
            ApiProblemDetails.of(
                HttpStatus.BAD_REQUEST,
                "bad-request",
                "Bad request",
                "The request body could not be read.",
                request));
  }

  /**
   * Builds the 400 problem for a request parameter with an invalid
   * value.
   *
   * @param exception the type-mismatch failure
   * @param request the request carrying the invalid value
   * @return the 400 problem
   */
  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ProblemDetail> handleTypeMismatch(
      MethodArgumentTypeMismatchException exception, HttpServletRequest request) {

    logger.debug("Request parameter with an invalid value", exception);
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(
            ApiProblemDetails.of(
                HttpStatus.BAD_REQUEST,
                "bad-request",
                "Bad request",
                "A request parameter has an invalid value.",
                request));
  }

  /**
   * Builds the problem for an exception that already carries a status:
   * the status is preserved, the reason becomes the detail.
   *
   * @param exception the status-carrying failure
   * @param request the request the problem answers
   * @return the problem for the exception's status
   */
  @ExceptionHandler(ResponseStatusException.class)
  public ResponseEntity<ProblemDetail> handleResponseStatus(
      ResponseStatusException exception, HttpServletRequest request) {

    HttpStatus status = HttpStatus.resolve(exception.getStatusCode().value());
    if (status == null) {
      status = HttpStatus.INTERNAL_SERVER_ERROR;
    }
    // Read the reason once: calling getReason() twice lets SpotBugs flag a
    // possible null dereference on the second call (CI-04).
    String reason = exception.getReason();
    String detail = reason != null && !reason.isBlank() ? reason : status.getReasonPhrase();
    return ResponseEntity.status(status)
        .body(
            ApiProblemDetails.of(
                status,
                ApiProblemDetails.slugFor(status),
                status.getReasonPhrase(),
                detail,
                request));
  }

  /**
   * Builds the 404 problem for a missing persisted entity.
   *
   * @param exception the not-found failure carrying the domain message
   * @param request the request that looked the entity up
   * @return the 404 problem
   */
  @ExceptionHandler(EntityNotFoundException.class)
  public ResponseEntity<ProblemDetail> handleNotFound(
      EntityNotFoundException exception, HttpServletRequest request) {

    String detail =
        exception.getMessage() != null && !exception.getMessage().isBlank()
            ? exception.getMessage()
            : "The requested resource was not found.";
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(
            ApiProblemDetails.of(HttpStatus.NOT_FOUND, "not-found", "Not found", detail, request));
  }

  /**
   * Builds the 404 problem for a path with no resource.
   *
   * @param exception the no-resource failure
   * @param request the request for the unknown path
   * @return the 404 problem
   */
  @ExceptionHandler(NoResourceFoundException.class)
  public ResponseEntity<ProblemDetail> handleNoResource(
      NoResourceFoundException exception, HttpServletRequest request) {

    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(
            ApiProblemDetails.of(
                HttpStatus.NOT_FOUND,
                "not-found",
                "Not found",
                "No resource exists at this path.",
                request));
  }

  /**
   * Builds the 405 problem for an unsupported HTTP method.
   *
   * @param exception the method-not-supported failure
   * @param request the request using the unsupported method
   * @return the 405 problem
   */
  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  public ResponseEntity<ProblemDetail> handleMethodNotSupported(
      HttpRequestMethodNotSupportedException exception, HttpServletRequest request) {

    return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
        .body(
            ApiProblemDetails.of(
                HttpStatus.METHOD_NOT_ALLOWED,
                "method-not-allowed",
                "Method not allowed",
                "The HTTP method is not supported for this path.",
                request));
  }

  /**
   * Builds the 415 problem for an unsupported request content type.
   *
   * @param exception the media-type-not-supported failure
   * @param request the request with the unsupported content type
   * @return the 415 problem
   */
  @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
  public ResponseEntity<ProblemDetail> handleMediaTypeNotSupported(
      HttpMediaTypeNotSupportedException exception, HttpServletRequest request) {

    return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
        .body(
            ApiProblemDetails.of(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "unsupported-media-type",
                "Unsupported media type",
                "The request content type is not supported.",
                request));
  }

  /**
   * Builds the 400 problem for a domain rejection carrying an
   * {@link IllegalArgumentException}.
   *
   * @param exception the invalid-argument failure
   * @param request the request that was rejected
   * @return the 400 problem
   */
  @ExceptionHandler(IllegalArgumentException.class)
  public ResponseEntity<ProblemDetail> handleIllegalArgument(
      IllegalArgumentException exception, HttpServletRequest request) {

    String detail =
        exception.getMessage() != null && !exception.getMessage().isBlank()
            ? exception.getMessage()
            : "The request is invalid.";
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(
            ApiProblemDetails.of(
                HttpStatus.BAD_REQUEST, "bad-request", "Bad request", detail, request));
  }

  /**
   * Builds the 409 problem for a persistence constraint violation
   * (e.g. a duplicate username or email). The underlying SQL detail
   * stays in the log.
   *
   * @param exception the constraint-violation failure
   * @param request the request that violated the constraint
   * @return the 409 problem
   */
  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ProblemDetail> handleConstraintViolation(
      DataIntegrityViolationException exception, HttpServletRequest request) {

    logger.warn("Persistence constraint violation", exception);
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(
            ApiProblemDetails.of(
                HttpStatus.CONFLICT,
                "conflict",
                "Conflict",
                "The request conflicts with existing data.",
                request));
  }

  /**
   * Builds the 409 problem for a lock conflict (GAME-11): a pessimistic lock could not be
   * acquired, a deadlock loser was rolled back, or a version check failed. The request was
   * not applied and is safe to retry; the underlying lock detail stays in the log.
   *
   * @param exception the lock-conflict failure
   * @param request the request that lost the lock race
   * @return the retryable 409 problem
   */
  @ExceptionHandler({
    CannotAcquireLockException.class,
    DeadlockLoserDataAccessException.class,
    OptimisticLockingFailureException.class,
    PessimisticLockException.class
  })
  public ResponseEntity<ProblemDetail> handleLockConflict(
      Exception exception, HttpServletRequest request) {

    logger.warn("Lock conflict, request is safe to retry", exception);
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(
            ApiProblemDetails.of(
                HttpStatus.CONFLICT,
                "conflict",
                "Conflict",
                "The request conflicts with a concurrent change. Please retry.",
                request));
  }

  /**
   * Builds the 503 problem for a failed call to another platform
   * service. The upstream cause stays in the log.
   *
   * @param exception the upstream failure
   * @param request the request that depended on the unavailable service
   * @return the 503 problem
   */
  @ExceptionHandler(UpstreamServiceException.class)
  public ResponseEntity<ProblemDetail> handleUpstreamUnavailable(
      UpstreamServiceException exception, HttpServletRequest request) {

    logger.warn("Upstream service unavailable", exception);
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
        .body(
            ApiProblemDetails.of(
                HttpStatus.SERVICE_UNAVAILABLE,
                "service-unavailable",
                "Service unavailable",
                "A required service is unavailable. Please try again later.",
                request));
  }

  /**
   * Builds the 401 problem for an authentication failure.
   *
   * @param exception the authentication failure
   * @param request the request that failed authentication
   * @return the 401 problem
   */
  @ExceptionHandler(AuthenticationException.class)
  public ResponseEntity<ProblemDetail> handleAuthentication(
      AuthenticationException exception, HttpServletRequest request) {

    logger.debug("Authentication failed", exception);
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .body(
            ApiProblemDetails.of(
                HttpStatus.UNAUTHORIZED,
                "unauthorized",
                "Unauthorized",
                "Authentication is required.",
                request));
  }

  /**
   * Builds the 403 problem for an authorization failure.
   *
   * @param exception the access-denied failure
   * @param request the request that was denied
   * @return the 403 problem
   */
  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<ProblemDetail> handleAccessDenied(
      AccessDeniedException exception, HttpServletRequest request) {

    logger.debug("Access denied", exception);
    return ResponseEntity.status(HttpStatus.FORBIDDEN)
        .body(
            ApiProblemDetails.of(
                HttpStatus.FORBIDDEN,
                "forbidden",
                "Forbidden",
                "You do not have permission to perform this action.",
                request));
  }

  /**
   * Builds the 500 problem for any other failure. The cause and stack
   * trace are logged with the request id and never exposed.
   *
   * @param exception the unexpected failure
   * @param request the request that failed
   * @return the 500 problem
   */
  @ExceptionHandler(Exception.class)
  public ResponseEntity<ProblemDetail> handleUnexpected(
      Exception exception, HttpServletRequest request) {

    logger.error("Unhandled exception", exception);
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
        .body(
            ApiProblemDetails.of(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "internal-error",
                "Internal server error",
                "An unexpected error occurred.",
                request));
  }

  private static String leafField(ConstraintViolation<?> violation) {

    String path = violation.getPropertyPath().toString();
    int lastDot = path.lastIndexOf('.');
    return lastDot >= 0 ? path.substring(lastDot + 1) : path;
  }
}
