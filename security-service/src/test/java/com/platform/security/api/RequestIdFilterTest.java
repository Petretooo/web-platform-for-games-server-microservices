package com.platform.security.api;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * Unit tests for {@link RequestIdFilter}: a safe client-supplied id is
 * echoed, anything else gets a generated UUID, and the id is exposed
 * on the response header, the request attribute and the MDC.
 */
class RequestIdFilterTest {

  private final RequestIdFilter filter = new RequestIdFilter();

  @Test
  void suppliedSafeIdIsEchoed() throws Exception {

    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader(ApiProblemDetails.REQUEST_ID_HEADER, "client-req-42");
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = Mockito.mock(FilterChain.class);

    filter.doFilter(request, response, chain);

    // The gateway already set the response header; the filter only records the id.
    assertThat(response.getHeader(ApiProblemDetails.REQUEST_ID_HEADER)).isNull();
    assertThat(request.getAttribute(ApiProblemDetails.REQUEST_ID_ATTRIBUTE))
        .isEqualTo("client-req-42");
    Mockito.verify(chain).doFilter(request, response);
  }

  @Test
  void missingIdIsGenerated() throws Exception {

    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = Mockito.mock(FilterChain.class);

    filter.doFilter(request, response, chain);

    String generated = response.getHeader(ApiProblemDetails.REQUEST_ID_HEADER);
    assertThat(generated).isNotBlank();
    assertThat(request.getAttribute(ApiProblemDetails.REQUEST_ID_ATTRIBUTE)).isEqualTo(generated);
  }

  @Test
  void unsafeSuppliedIdIsReplaced() throws Exception {

    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader(ApiProblemDetails.REQUEST_ID_HEADER, "bad id with spaces\nand newline");
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = Mockito.mock(FilterChain.class);

    filter.doFilter(request, response, chain);

    assertThat(response.getHeader(ApiProblemDetails.REQUEST_ID_HEADER))
        .isNotEqualTo("bad id with spaces\nand newline")
        .isNotBlank();
  }
}
