package com.platform.gateway.config;

import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Assigns every request a correlation id (API-02): an incoming
 * {@code X-Request-Id} header is echoed when it is a safe token,
 * otherwise a fresh UUID is generated. The id is set on the response
 * header and stored as an exchange attribute for
 * {@link GatewayProblemDetails} and downstream error handling.
 */
@Component
public class RequestIdGlobalFilter implements GlobalFilter, Ordered {

  /** Accepted shape of a client-supplied request id. */
  private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9._-]{1,128}");

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {

    String requestId = resolveRequestId(exchange);
    exchange.getAttributes().put(GatewayProblemDetails.REQUEST_ID_ATTRIBUTE, requestId);
    exchange.getResponse().getHeaders().set(GatewayProblemDetails.REQUEST_ID_HEADER, requestId);
    // Forward the id downstream so every service answers with the same
    // requestId instead of minting its own.
    ServerWebExchange forwarded =
        exchange
            .mutate()
            .request(
                exchange
                    .getRequest()
                    .mutate()
                    .header(GatewayProblemDetails.REQUEST_ID_HEADER, requestId)
                    .build())
            .build();
    return chain.filter(forwarded);
  }

  @Override
  public int getOrder() {

    return -100;
  }

  private static String resolveRequestId(ServerWebExchange exchange) {

    String supplied =
        exchange.getRequest().getHeaders().getFirst(GatewayProblemDetails.REQUEST_ID_HEADER);
    if (supplied != null && SAFE_ID.matcher(supplied).matches()) {
      return supplied;
    }
    return UUID.randomUUID().toString();
  }
}
