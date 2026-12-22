package com.platform.eureka;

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
 * Tests for {@link EurekaServerApplication}: the production entry point must boot the registry
 * exactly the way the service starts in production, and the booted server must serve its Eureka
 * dashboard.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class EurekaServerApplicationTest {

  /**
   * Command-line setting that binds the embedded server to a random free port, keeping the test
   * clear of the production port 8761 held by the running instance.
   */
  private static final String RANDOM_PORT_SETTING = "--server.port=0";

  /**
   * URL scheme of the dashboard request.
   */
  private static final String HTTP_SCHEME = "http://";

  /**
   * Host the dashboard is requested from; the server binds to localhost in the test.
   */
  private static final String LOCAL_HOST = "localhost";

  /**
   * Separator between host and port in the dashboard URL.
   */
  private static final String PORT_SEPARATOR = ":";

  /**
   * Path of the Eureka dashboard served at the server root.
   */
  private static final String DASHBOARD_PATH = "/";

  /**
   * HTTP status a successfully served dashboard must return.
   */
  private static final int OK_STATUS = 200;

  @LocalServerPort private int port;

  @Test
  void testMainStartsTheEurekaServer() {

    String[] startupArgs = new String[] {RANDOM_PORT_SETTING};
    EurekaServerApplication.main(startupArgs);
  }

  @Test
  void testDashboardIsServed() throws IOException, InterruptedException {

    URI dashboardUri =
        URI.create(HTTP_SCHEME + LOCAL_HOST + PORT_SEPARATOR + port + DASHBOARD_PATH);
    HttpRequest dashboardRequest = HttpRequest.newBuilder(dashboardUri).GET().build();
    HttpResponse.BodyHandler<String> responseHandler = HttpResponse.BodyHandlers.ofString();
    HttpClient httpClient = HttpClient.newHttpClient();

    HttpResponse<String> dashboardResponse = httpClient.send(dashboardRequest, responseHandler);

    int statusCode = dashboardResponse.statusCode();
    assertThat(statusCode).isEqualTo(OK_STATUS);
  }
}
