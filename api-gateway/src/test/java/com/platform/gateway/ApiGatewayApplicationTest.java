package com.platform.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Tests for {@link ApiGatewayApplication}: the production entry point must boot the gateway
 * exactly the way the service starts in production, and the booted gateway must enforce the
 * authentication filter on its live route table - externally forbidden paths are rejected
 * without reaching any upstream service, protected paths are rejected without a token.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      GatewayTestSettings.EUREKA_DISABLED_PROPERTY,
      // SEC-05: no committed secret default remains; tests inject their own.
      "platform.app.jwtSecret=test-only-jwt-secret-0123456789abcdef0123456789abcdef"
    })
public class ApiGatewayApplicationTest {

  /**
   * URL scheme of the requests sent to the com.platform.gateway.
   */
  private static final String HTTP_SCHEME = "http://";

  /**
   * Host the requests are sent to; the server binds to localhost in the tests.
   */
  private static final String LOCAL_HOST = "localhost";

  /**
   * Separator between host and port in the request URL.
   */
  private static final String PORT_SEPARATOR = ":";

  /**
   * Path of the user collection the gateway forbids for external callers.
   */
  private static final String USERS_COLLECTION_PATH = "/api/v1/users";

  /**
   * Protected game path the gateway rejects without a token.
   */
  private static final String PROTECTED_GAME_PATH = "/api/v1/tictactoe/rooms/42";

  /**
   * HTTP status the gateway returns for externally forbidden paths.
   */
  private static final int FORBIDDEN_STATUS = 403;

  /**
   * HTTP status the gateway returns for requests without a valid token.
   */
  private static final int UNAUTHORIZED_STATUS = 401;

  @LocalServerPort private int port;

  @Test
  void testMainStartsTheApiGateway() {

    String[] startupArgs = {
      GatewayTestSettings.RANDOM_PORT_SETTING,
      GatewayTestSettings.EUREKA_DISABLED_SETTING,
      // SEC-05: no committed secret default remains; inject a test-only secret.
      "--platform.app.jwtSecret=test-only-jwt-secret-0123456789abcdef0123456789abcdef"
    };
    ApiGatewayApplication.main(startupArgs);
  }

  @Test
  void testUserCollectionIsForbiddenWithoutToken() throws IOException, InterruptedException {

    URI usersUri =
        URI.create(HTTP_SCHEME + LOCAL_HOST + PORT_SEPARATOR + port + USERS_COLLECTION_PATH);
    HttpRequest usersRequest = HttpRequest.newBuilder(usersUri).GET().build();
    HttpResponse.BodyHandler<String> responseHandler = HttpResponse.BodyHandlers.ofString();
    HttpClient httpClient = HttpClient.newHttpClient();

    HttpResponse<String> usersResponse = httpClient.send(usersRequest, responseHandler);

    int statusCode = usersResponse.statusCode();
    assertThat(statusCode).isEqualTo(FORBIDDEN_STATUS);
  }

  @Test
  void testProtectedGamePathRequiresToken() throws IOException, InterruptedException {

    URI gameUri =
        URI.create(HTTP_SCHEME + LOCAL_HOST + PORT_SEPARATOR + port + PROTECTED_GAME_PATH);
    HttpRequest gameRequest = HttpRequest.newBuilder(gameUri).GET().build();
    HttpResponse.BodyHandler<String> responseHandler = HttpResponse.BodyHandlers.ofString();
    HttpClient httpClient = HttpClient.newHttpClient();

    HttpResponse<String> gameResponse = httpClient.send(gameRequest, responseHandler);

    int statusCode = gameResponse.statusCode();
    assertThat(statusCode).isEqualTo(UNAUTHORIZED_STATUS);
  }
}
