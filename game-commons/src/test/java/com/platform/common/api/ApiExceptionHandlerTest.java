package com.platform.common.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.PessimisticLockException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.server.ResponseStatusException;

/**
 * Unit tests for {@link ApiExceptionHandler}: every failure becomes a
 * {@link ProblemDetail} with a stable type, a safe detail, the request
 * instance and a requestId — never a stack trace.
 */
class ApiExceptionHandlerTest {

  private final ApiExceptionHandler handler = new ApiExceptionHandler();

  private static MockHttpServletRequest request() {

    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRequestURI("/api/v1/hangman/games/42");
    request.setAttribute(ApiProblemDetails.REQUEST_ID_ATTRIBUTE, "req-123");
    return request;
  }

  @Test
  void bodyValidationReturnsFieldLevelErrorsSortedByField() {

    BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "form");
    bindingResult.addError(new FieldError("form", "username", "must not be blank"));
    bindingResult.addError(new FieldError("form", "email", "must be a well-formed email address"));
    MethodArgumentNotValidException exception =
        new MethodArgumentNotValidException(null, bindingResult);

    ResponseEntity<ProblemDetail> response = handler.handleBodyValidation(exception, request());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    ProblemDetail body = response.getBody();
    assertThat(body.getType()).hasToString("/errors/validation");
    assertThat(body.getTitle()).isEqualTo("Validation failed");
    assertThat(body.getInstance()).hasToString("/api/v1/hangman/games/42");
    assertThat(body.getProperties()).containsEntry("requestId", "req-123");
    assertThat(body.getProperties().get("fieldErrors"))
        .isEqualTo(
            java.util.List.of(
                new ApiProblemDetails.FieldError("email", "must be a well-formed email address"),
                new ApiProblemDetails.FieldError("username", "must not be blank")));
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

    ResponseEntity<ProblemDetail> response =
        handler.handleParameterValidation(exception, request());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(response.getBody().getProperties().get("fieldErrors"))
        .isEqualTo(
            java.util.List.of(
                new ApiProblemDetails.FieldError("letter", "size must be between 1 and 1")));
  }

  @Test
  void responseStatusExceptionPreservesStatusAndReason() {

    ResponseStatusException exception =
        new ResponseStatusException(HttpStatus.NOT_FOUND, "Player not found");

    ResponseEntity<ProblemDetail> response = handler.handleResponseStatus(exception, request());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(response.getBody().getType()).hasToString("/errors/not-found");
    assertThat(response.getBody().getDetail()).isEqualTo("Player not found");
  }

  @Test
  void entityNotFoundReturns404WithDomainDetail() {

    ResponseEntity<ProblemDetail> response =
        handler.handleNotFound(new EntityNotFoundException("Game room not found: 42"), request());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(response.getBody().getDetail()).isEqualTo("Game room not found: 42");
  }

  @Test
  void illegalArgumentReturns400WithDomainDetail() {

    ResponseEntity<ProblemDetail> response =
        handler.handleIllegalArgument(
            new IllegalArgumentException("letter must be a single character"), request());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(response.getBody().getType()).hasToString("/errors/bad-request");
    assertThat(response.getBody().getDetail()).isEqualTo("letter must be a single character");
  }

  @Test
  void constraintViolationReturns409WithoutSqlDetail() {

    ResponseEntity<ProblemDetail> response =
        handler.handleConstraintViolation(
            new DataIntegrityViolationException("Duplicate entry 'petar' for key 'username'"),
            request());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(response.getBody().getType()).hasToString("/errors/conflict");
    assertThat(response.getBody().getDetail()).doesNotContain("Duplicate entry");
  }

  @Test
  void lockTimeoutReturnsRetryable409() {

    ResponseEntity<ProblemDetail> response =
        handler.handleLockConflict(new CannotAcquireLockException("lock wait timeout"), request());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(response.getBody().getType()).hasToString("/errors/conflict");
    assertThat(response.getBody().getDetail()).contains("retry");
    assertThat(response.getBody().getDetail()).doesNotContain("lock wait timeout");
  }

  @Test
  void deadlockLoserReturnsRetryable409() {

    ResponseEntity<ProblemDetail> response =
        handler.handleLockConflict(
            new DeadlockLoserDataAccessException("deadlock", new RuntimeException("deadlock")),
            request());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(response.getBody().getDetail()).contains("retry");
  }

  @Test
  void pessimisticLockFailureReturnsRetryable409() {

    ResponseEntity<ProblemDetail> response =
        handler.handleLockConflict(
            new PessimisticLockException("could not obtain lock"), request());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(response.getBody().getDetail()).contains("retry");
  }

  @Test
  void upstreamFailureReturns503WithoutCauseDetail() {

    ResponseEntity<ProblemDetail> response =
        handler.handleUpstreamUnavailable(
            new UpstreamServiceException("Connection refused: user-service"), request());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    assertThat(response.getBody().getType()).hasToString("/errors/service-unavailable");
    assertThat(response.getBody().getDetail()).doesNotContain("Connection refused");
  }

  @Test
  void authenticationFailureReturns401() {

    ResponseEntity<ProblemDetail> response =
        handler.handleAuthentication(new BadCredentialsException("Bad credentials"), request());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(response.getBody().getType()).hasToString("/errors/unauthorized");
  }

  @Test
  void accessDeniedReturns403() {

    ResponseEntity<ProblemDetail> response =
        handler.handleAccessDenied(new AccessDeniedException("denied"), request());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    assertThat(response.getBody().getType()).hasToString("/errors/forbidden");
  }

  @Test
  void methodNotSupportedReturns405() {

    ResponseEntity<ProblemDetail> response =
        handler.handleMethodNotSupported(
            new HttpRequestMethodNotSupportedException("DELETE"), request());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
    assertThat(response.getBody().getType()).hasToString("/errors/method-not-allowed");
  }

  @Test
  void unexpectedFailureReturns500WithoutStackTrace() {

    ResponseEntity<ProblemDetail> response =
        handler.handleUnexpected(new RuntimeException("boom: secret internals"), request());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    assertThat(response.getBody().getType()).hasToString("/errors/internal-error");
    assertThat(response.getBody().getDetail()).isEqualTo("An unexpected error occurred.");
    assertThat(response.getBody().getDetail()).doesNotContain("secret internals");
  }

  @Test
  void unreadableBodyReturns400() {

    ResponseEntity<ProblemDetail> response =
        handler.handleUnreadableBody(
            new org.springframework.http.converter.HttpMessageNotReadableException(
                "bad json", null),
            request());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(response.getBody().getType()).hasToString("/errors/bad-request");
  }

  @Test
  void typeMismatchReturns400() {

    ResponseEntity<ProblemDetail> response =
        handler.handleTypeMismatch(
            new org.springframework.web.method.annotation.MethodArgumentTypeMismatchException(
                "not-a-number", int.class, "page", null, null),
            request());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
  }

  @Test
  void noResourceReturns404() {

    ResponseEntity<ProblemDetail> response =
        handler.handleNoResource(
            new org.springframework.web.servlet.resource.NoResourceFoundException(
                org.springframework.http.HttpMethod.GET, "/api/v1/nope", "application/json"),
            request());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(response.getBody().getType()).hasToString("/errors/not-found");
  }

  @Test
  void mediaTypeNotSupportedReturns415() {

    ResponseEntity<ProblemDetail> response =
        handler.handleMediaTypeNotSupported(
            new org.springframework.web.HttpMediaTypeNotSupportedException("text/plain"),
            request());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    assertThat(response.getBody().getType()).hasToString("/errors/unsupported-media-type");
  }

  @Test
  void responseStatusWithoutReasonUsesStatusPhrase() {

    ResponseEntity<ProblemDetail> response =
        handler.handleResponseStatus(new ResponseStatusException(HttpStatus.FORBIDDEN), request());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    assertThat(response.getBody().getDetail()).isEqualTo("Forbidden");
  }

  @Test
  void requestIdFallsBackToGeneratedUuidWhenFilterDidNotRun() {

    MockHttpServletRequest bareRequest = new MockHttpServletRequest();
    bareRequest.setRequestURI("/api/v1/users");

    ResponseEntity<ProblemDetail> response =
        handler.handleIllegalArgument(new IllegalArgumentException("bad"), bareRequest);

    assertThat(response.getBody().getProperties().get("requestId")).isNotNull();
  }

  @Test
  void handlerIsRegisteredByAutoConfiguration() {

    ApiErrorAutoConfiguration configuration = new ApiErrorAutoConfiguration();

    assertThat(configuration.apiExceptionHandler()).isInstanceOf(ApiExceptionHandler.class);
    assertThat(configuration.requestIdFilter().getFilter()).isInstanceOf(RequestIdFilter.class);
  }
}
