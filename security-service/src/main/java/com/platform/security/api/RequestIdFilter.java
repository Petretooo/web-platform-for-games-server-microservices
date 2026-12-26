package com.platform.security.api;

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
    boolean alreadyAssigned = supplied != null && SAFE_ID.matcher(supplied).matches();
    String requestId = supplied;
    // When the gateway assigned the id it already set the response header;
    // only set it here for direct (non-gateway) calls, with a fresh id.
    if (!alreadyAssigned) {
      requestId = UUID.randomUUID().toString();
      response.setHeader(ApiProblemDetails.REQUEST_ID_HEADER, requestId);
    }
    request.setAttribute(ApiProblemDetails.REQUEST_ID_ATTRIBUTE, requestId);
    MDC.put(MDC_KEY, requestId);
    try {
      filterChain.doFilter(request, response);
    } finally {
      MDC.remove(MDC_KEY);
    }
  }
}
