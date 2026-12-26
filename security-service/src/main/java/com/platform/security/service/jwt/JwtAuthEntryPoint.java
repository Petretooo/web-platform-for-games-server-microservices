package com.platform.security.service.jwt;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.security.api.ApiProblemDetails;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * The entry point answering unauthenticated requests: every request reaching the security chain
 * without an authentication is rejected with 401 and the platform's standardized
 * {@link ProblemDetail} (API-02), carrying the fixed unauthorized message as its detail.
 */
@Component
public class JwtAuthEntryPoint implements AuthenticationEntryPoint {

  /**
   * The message sent back with the 401. Wire contract: the clients read this exact text; must not
   * change.
   */
  static final String UNAUTHORIZED_MESSAGE = "Error -> Unauthorized";

  /**
   * The logger reporting the rejections.
   */
  private static final Logger logger = LoggerFactory.getLogger(JwtAuthEntryPoint.class);

  /**
   * The serializer writing the problem body.
   */
  private final ObjectMapper objectMapper;

  /**
   * Constructs the entry point over the JSON serializer.
   *
   * @param objectMapper the serializer writing the problem body
   */
  public JwtAuthEntryPoint(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  /**
   * Logs the rejection and answers the request with 401 and the standardized problem body.
   *
   * @param request the request reaching the chain without an authentication
   * @param response the response answering the request
   * @param authException the authentication failure that triggered the entry point
   * @throws IOException when the response cannot be written
   * @throws ServletException when the response cannot be written
   */
  @Override
  public void commence(
      HttpServletRequest request,
      HttpServletResponse response,
      AuthenticationException authException)
      throws IOException, ServletException {

    if (logger.isErrorEnabled()) {
      logger.error("Unauthorized error. Message - {}", authException.getMessage());
    }
    ProblemDetail problem =
        ApiProblemDetails.of(
            HttpStatus.UNAUTHORIZED, "unauthorized", "Unauthorized", UNAUTHORIZED_MESSAGE, request);
    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    java.util.Map<String, Object> properties = problem.getProperties();
    Object requestId = properties == null ? null : properties.get("requestId");
    response.setHeader(ApiProblemDetails.REQUEST_ID_HEADER, String.valueOf(requestId));
    objectMapper.writeValue(response.getOutputStream(), problem);
  }
}
