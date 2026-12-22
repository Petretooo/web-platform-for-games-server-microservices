package com.platform.security.service.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

/**
 * Unit tests for {@link JwtAuthTokenFilter}: a request carrying a valid Bearer token is
 * authenticated with the user behind the token, and every other request — no header, a non-Bearer
 * header, an invalid token or a failing user lookup — passes through anonymously without breaking
 * the chain.
 */
@ExtendWith(MockitoExtension.class)
class JwtAuthTokenFilterTest {

  private static final String USERNAME = "petar";

  private static final String PASSWORD_HASH = "hashed-password";

  private static final String ROLE_NAME = "ROLE_USER";

  private static final String JWT = "platform.jwt.token";

  private static final String BEARER_HEADER_VALUE = "Bearer platform.jwt.token";

  private static final String BASIC_HEADER_VALUE = "Basic dXNlcjpwYXNz";

  @Mock private JwtProvider tokenProvider;

  @Mock private UserDetailsService userDetailsService;

  @Mock private FilterChain filterChain;

  @InjectMocks private JwtAuthTokenFilter jwtAuthTokenFilter;

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  private static User userDetails() {
    return new User(USERNAME, PASSWORD_HASH, List.of(new SimpleGrantedAuthority(ROLE_NAME)));
  }

  @Test
  void testRequestWithoutAnAuthorizationHeaderPassesThroughAnonymous() throws Exception {

    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    jwtAuthTokenFilter.doFilterInternal(request, response, filterChain);

    verify(filterChain).doFilter(request, response);
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    verify(tokenProvider, never()).validateJwtToken(JWT);
  }

  @Test
  void testNonBearerAuthorizationHeaderPassesThroughAnonymous() throws Exception {

    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader(JwtAuthTokenFilter.AUTHORIZATION_HEADER, BASIC_HEADER_VALUE);
    MockHttpServletResponse response = new MockHttpServletResponse();

    jwtAuthTokenFilter.doFilterInternal(request, response, filterChain);

    verify(filterChain).doFilter(request, response);
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
  }

  @Test
  void testValidBearerTokenAuthenticatesTheRequest() throws Exception {

    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader(JwtAuthTokenFilter.AUTHORIZATION_HEADER, BEARER_HEADER_VALUE);
    MockHttpServletResponse response = new MockHttpServletResponse();

    when(tokenProvider.validateJwtToken(JWT)).thenReturn(true);
    when(tokenProvider.getUserNameFromJwtToken(JWT)).thenReturn(USERNAME);
    when(userDetailsService.loadUserByUsername(USERNAME)).thenReturn(userDetails());

    jwtAuthTokenFilter.doFilterInternal(request, response, filterChain);

    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    assertThat(authentication).isNotNull();
    assertThat(authentication.getPrincipal()).isEqualTo(userDetails());
    assertThat(authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority))
        .containsExactly(ROLE_NAME);
    verify(filterChain).doFilter(request, response);
  }

  @Test
  void testInvalidTokenPassesThroughAnonymous() throws Exception {

    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader(JwtAuthTokenFilter.AUTHORIZATION_HEADER, BEARER_HEADER_VALUE);
    MockHttpServletResponse response = new MockHttpServletResponse();

    when(tokenProvider.validateJwtToken(JWT)).thenReturn(false);

    jwtAuthTokenFilter.doFilterInternal(request, response, filterChain);

    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    verify(filterChain).doFilter(request, response);
  }

  @Test
  void testFailingUserLookupPassesThroughAnonymous() throws Exception {

    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader(JwtAuthTokenFilter.AUTHORIZATION_HEADER, BEARER_HEADER_VALUE);
    MockHttpServletResponse response = new MockHttpServletResponse();

    when(tokenProvider.validateJwtToken(JWT)).thenReturn(true);
    when(tokenProvider.getUserNameFromJwtToken(JWT)).thenReturn(USERNAME);
    when(userDetailsService.loadUserByUsername(USERNAME))
        .thenThrow(new UsernameNotFoundException(USERNAME));

    jwtAuthTokenFilter.doFilterInternal(request, response, filterChain);

    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    verify(filterChain).doFilter(request, response);
  }

  @Test
  void testFilterRunsOncePerRequest() throws Exception {

    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();
    MockFilterChain mockFilterChain = new MockFilterChain();

    jwtAuthTokenFilter.doFilter(request, response, mockFilterChain);

    assertThat(mockFilterChain.getRequest()).isSameAs(request);
  }
}
