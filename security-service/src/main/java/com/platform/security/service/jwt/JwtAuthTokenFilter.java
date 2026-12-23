package com.platform.security.service.jwt;

import com.platform.security.util.UserServiceException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * The JWT filter of the platform: a request carrying a valid platform token is authenticated with
 * the user behind the token, and every other request passes through untouched. A failure to
 * authenticate never breaks the chain — it is logged and the request continues anonymously.
 */
public class JwtAuthTokenFilter extends OncePerRequestFilter {

  /**
   * The HTTP header carrying the platform token. Wire contract: must not change.
   */
  static final String AUTHORIZATION_HEADER = "Authorization";

  /**
   * The token type prefix of the authorization header value. Wire contract: must not change.
   */
  static final String BEARER_PREFIX = "Bearer ";

  /**
   * The logger reporting the failed authentications.
   */
  private static final Logger logger = LoggerFactory.getLogger(JwtAuthTokenFilter.class);

  /**
   * The provider validating the platform tokens.
   */
  private final JwtProvider tokenProvider;

  /**
   * The user details service loading the user behind a validated token.
   */
  private final UserDetailsService userDetailsService;

  /**
   * Constructs the filter over the token provider and the user details service.
   *
   * @param tokenProvider the provider validating the platform tokens
   * @param userDetailsService the service loading the user behind a validated token
   */
  public JwtAuthTokenFilter(JwtProvider tokenProvider, UserDetailsService userDetailsService) {
    this.tokenProvider = tokenProvider;
    this.userDetailsService = userDetailsService;
  }

  /**
   * Authenticates the request when it carries a valid token, then always continues the chain.
   *
   * @param request the request being filtered
   * @param response the response being filtered
   * @param filterChain the chain continuing after the filter
   * @throws ServletException when a downstream servlet fails
   * @throws IOException when a downstream servlet fails
   */
  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {

    try {
      authenticateRequest(request);
    } catch (JwtException
        | UserServiceException
        | UsernameNotFoundException
        | IllegalArgumentException exception) {
      // A bad token or an unreachable user service must not break the chain: the
      // request continues unauthenticated and the entry point answers 401.
      logger.error("Can NOT set user authentication -> Message: {}", exception);
    }

    filterChain.doFilter(request, response);
  }

  private void authenticateRequest(HttpServletRequest request) {

    String jwt = getJwt(request);
    if (jwt == null || !tokenProvider.validateJwtToken(jwt)) {
      return;
    }

    String username = tokenProvider.getUserNameFromJwtToken(jwt);
    UserDetails userDetails = userDetailsService.loadUserByUsername(username);

    UsernamePasswordAuthenticationToken authentication =
        new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());

    WebAuthenticationDetailsSource detailsSource = new WebAuthenticationDetailsSource();
    authentication.setDetails(detailsSource.buildDetails(request));

    SecurityContextHolder.getContext().setAuthentication(authentication);
  }

  private String getJwt(HttpServletRequest request) {
    // Guarded switch pattern: only a Bearer header carries a token.
    return switch (request.getHeader(AUTHORIZATION_HEADER)) {
      case null -> null;
      case String header when header.startsWith(BEARER_PREFIX) ->
          header.substring(BEARER_PREFIX.length());
      default -> null;
    };
  }
}
