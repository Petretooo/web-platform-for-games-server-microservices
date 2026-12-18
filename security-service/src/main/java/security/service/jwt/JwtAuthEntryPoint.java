package security.service.jwt;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * The entry point answering unauthenticated requests: every request reaching the security chain
 * without an authentication is rejected with 401 and the fixed unauthorized message.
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
   * Logs the rejection and answers the request with 401 and the unauthorized message.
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

    logger.error("Unauthorized error. Message - {}", authException.getMessage());
    response.sendError(HttpServletResponse.SC_UNAUTHORIZED, UNAUTHORIZED_MESSAGE);
  }
}
