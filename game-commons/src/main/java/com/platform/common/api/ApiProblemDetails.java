package com.platform.common.api;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;

/**
 * Factory for the platform's standardized error body (API-02): an RFC
 * 7807 {@link ProblemDetail} with a stable {@code type} URI, the HTTP
 * {@code status}, a short {@code title}, a safe {@code detail} (never a
 * stack trace or an internal cause), the request {@code instance} path
 * and a {@code requestId} extension correlating the response with the
 * server log. Every REST service builds its errors through this factory
 * so clients see one shape everywhere.
 */
public final class ApiProblemDetails {

  /** Header carrying the request id on every response. */
  public static final String REQUEST_ID_HEADER = "X-Request-Id";

  /** Request attribute holding the request id for the current request. */
  public static final String REQUEST_ID_ATTRIBUTE =
      ApiProblemDetails.class.getName() + ".REQUEST_ID";

  /** Base of every error {@code type} URI, e.g. {@code /errors/not-found}. */
  public static final String TYPE_BASE = "/errors/";

  private ApiProblemDetails() {}

  /**
   * One violated constraint on one request field, carried in the
   * {@code fieldErrors} extension of a validation problem.
   *
   * @param field the request field (body property or parameter name)
   * @param message the constraint message
   */
  public record FieldError(String field, String message) {}

  /**
   * Builds the 400 validation problem, one field error per violated
   * constraint, sorted by field name.
   *
   * @param request the request that failed validation
   * @param fieldErrors the violated constraints, sorted by field
   * @return the validation problem
   */
  public static ProblemDetail validation(HttpServletRequest request, List<FieldError> fieldErrors) {

    ProblemDetail problem =
        of(
            HttpStatus.BAD_REQUEST,
            "validation",
            "Validation failed",
            "One or more request fields are invalid.",
            request);
    problem.setProperty("fieldErrors", fieldErrors);
    return problem;
  }

  /**
   * Builds a problem for the given status and error slug.
   *
   * @param status the HTTP status of the problem
   * @param slug the error slug appended to {@link #TYPE_BASE}
   * @param title the short human summary of the problem
   * @param detail the safe, client-facing explanation
   * @param request the request the problem answers
   * @return the problem
   */
  public static ProblemDetail of(
      HttpStatus status, String slug, String title, String detail, HttpServletRequest request) {

    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setTitle(title);
    problem.setType(URI.create(TYPE_BASE + slug));
    problem.setDetail(detail);
    // The resolver may invoke handlers without a request context; never
    // dereference a null request (CI-04 SpotBugs NP_NULL_ON_SOME_PATH).
    if (request != null) {
      problem.setInstance(URI.create(request.getRequestURI()));
      problem.setProperty("requestId", requestId(request));
    }
    return problem;
  }

  /**
   * Builds a problem from a status code, deriving the slug and title
   * from the status itself.
   *
   * @param statusCode the HTTP status of the problem
   * @param detail the safe, client-facing explanation
   * @param request the request the problem answers
   * @return the problem
   */
  public static ProblemDetail of(
      HttpStatusCode statusCode, String detail, HttpServletRequest request) {

    HttpStatus status = HttpStatus.resolve(statusCode.value());
    if (status == null) {
      status = HttpStatus.INTERNAL_SERVER_ERROR;
    }
    return of(status, slugFor(status), status.getReasonPhrase(), detail, request);
  }

  /**
   * The error slug for a status, used as the {@code type} suffix.
   *
   * @param status the HTTP status
   * @return the slug, e.g. {@code not-found}
   */
  public static String slugFor(HttpStatus status) {

    return switch (status) {
      case BAD_REQUEST -> "bad-request";
      case UNAUTHORIZED -> "unauthorized";
      case FORBIDDEN -> "forbidden";
      case NOT_FOUND -> "not-found";
      case METHOD_NOT_ALLOWED -> "method-not-allowed";
      case CONFLICT -> "conflict";
      case UNSUPPORTED_MEDIA_TYPE -> "unsupported-media-type";
      case SERVICE_UNAVAILABLE, BAD_GATEWAY, GATEWAY_TIMEOUT -> "service-unavailable";
      case INTERNAL_SERVER_ERROR -> "internal-error";
      default -> "error";
    };
  }

  /**
   * The request id for the current request: the one {@link RequestIdFilter}
   * assigned, or a fresh UUID when the filter did not run (defensive
   * fallback, e.g. for security entry points).
   *
   * @param request the current request
   * @return the request id
   */
  public static String requestId(HttpServletRequest request) {

    Object assigned = request.getAttribute(REQUEST_ID_ATTRIBUTE);
    if (assigned instanceof String id && !id.isBlank()) {
      return id;
    }
    return UUID.randomUUID().toString();
  }

  /**
   * The extension properties a problem carries beyond the RFC 7807
   * members, for tests and callers that need to inspect them.
   *
   * @param problem the problem to inspect
   * @return the extension properties
   */
  public static Map<String, Object> properties(ProblemDetail problem) {

    return problem.getProperties();
  }
}
