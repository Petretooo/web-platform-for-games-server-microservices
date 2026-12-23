package com.platform.security.api;

import java.io.IOException;
import java.util.List;
import org.slf4j.MDC;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

/**
 * Forwards the correlation id assigned by {@link RequestIdFilter} to downstream services (API-05
 * trace propagation): when the current request thread carries a {@code requestId} in the logging
 * MDC, it is sent as the {@code X-Request-Id} header on the outbound call, so one user action can
 * be traced across services. Requests made outside a request thread (no MDC entry) are sent
 * unchanged.
 *
 * <p>Local copy of {@code com.platform.common.api.RequestIdPropagatingInterceptor}: this service
 * does not depend on game-commons.
 */
public class RequestIdPropagatingInterceptor implements ClientHttpRequestInterceptor {

  @Override
  public ClientHttpResponse intercept(
      HttpRequest request, byte[] body, ClientHttpRequestExecution execution) throws IOException {
    String requestId = MDC.get(RequestIdFilter.MDC_KEY);
    if (requestId != null && !requestId.isBlank()) {
      request.getHeaders().put(ApiProblemDetails.REQUEST_ID_HEADER, List.of(requestId));
    }
    return execution.execute(request, body);
  }
}
