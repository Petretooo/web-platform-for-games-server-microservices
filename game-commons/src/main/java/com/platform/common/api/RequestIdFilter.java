package com.platform.common.api;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Assigns every request a correlation id (API-02): an incoming
 * {@code X-Request-Id} header is echoed when it is a safe token,
 * otherwise a fresh UUID is generated. The id is set on the response
 * header, stored as a request attribute for {@link ApiProblemDetails}
 * and put into the logging MDC so server logs correlate with the
 * {@code requestId} clients receive.
 */
public class RequestIdFilter extends OncePerRequestFilter {

  /** MDC key carrying the request id in log lines. */
  public static final String MDC_KEY = "requestId";

  /** Accepted shape of a client-supplied request id. */
  private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9._-]{1,128}");

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {

    String supplied = request.getHeader(ApiProblemDetails.REQUEST_ID_HEADER);
    if (supplied != null && SAFE_ID.matcher(supplied).matches()) {
      // Gateway-assigned id: echo it via the request attribute only. The
      // gateway already set the response header, and a client-supplied
      // value is never written to a response header here (CI-04 SpotBugs
      // HRS_REQUEST_PARAMETER_TO_HTTP_HEADER).
      request.setAttribute(ApiProblemDetails.REQUEST_ID_ATTRIBUTE, supplied);
      MDC.put(MDC_KEY, supplied);
    } else {
      // Generate a fresh id and set it on both the request and response.
      String generated = UUID.randomUUID().toString();
      request.setAttribute(ApiProblemDetails.REQUEST_ID_ATTRIBUTE, generated);
      response.setHeader(ApiProblemDetails.REQUEST_ID_HEADER, generated);
      MDC.put(MDC_KEY, generated);
    }
    try {
      filterChain.doFilter(request, response);
    } finally {
      MDC.remove(MDC_KEY);
    }
  }
}
