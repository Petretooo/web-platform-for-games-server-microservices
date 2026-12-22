package com.platform.security.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpRequestResponseHolder;

/**
 * Unit tests for {@link SessionSecurityContextRepository}: the context is saved into a session
 * only when it carries an authentication, and loading never yields null.
 */
class SessionSecurityContextRepositoryTest {

  private static final String USERNAME = "petar";

  private final SessionSecurityContextRepository repository =
      new SessionSecurityContextRepository();

  private static SecurityContext authenticatedContext() {

    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(new UsernamePasswordAuthenticationToken(USERNAME, "password"));
    return context;
  }

  @Test
  void testSaveContextStoresAnAuthenticatedContextIntoANewSession() {

    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    repository.saveContext(authenticatedContext(), request, response);

    assertThat(request.getSession(false)).isNotNull();

    SecurityContext loaded =
        repository.loadContext(new HttpRequestResponseHolder(request, response));
    assertThat(loaded.getAuthentication()).isNotNull();
    assertThat(loaded.getAuthentication().getName()).isEqualTo(USERNAME);
  }

  @Test
  void testSaveContextIgnoresANullContext() {

    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    repository.saveContext(null, request, response);

    assertThat(request.getSession(false)).isNull();
  }

  @Test
  void testSaveContextIgnoresAContextWithoutAnAuthentication() {

    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    SecurityContext emptyContext = SecurityContextHolder.createEmptyContext();

    repository.saveContext(emptyContext, request, response);

    assertThat(request.getSession(false)).isNull();
  }

  @Test
  void testLoadContextYieldsAnEmptyContextWithoutASession() {

    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    SecurityContext loaded =
        repository.loadContext(new HttpRequestResponseHolder(request, response));

    assertThat(loaded).isNotNull();
    assertThat(loaded.getAuthentication()).isNull();
  }
}
