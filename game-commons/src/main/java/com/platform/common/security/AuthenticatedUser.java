package com.platform.common.security;

import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.server.ResponseStatusException;

/**
 * Resolves the verified actor of the current request from the {@link SecurityContext} bound by
 * {@link JwtAuthFilter}. Handlers must use this instead of trusting user ids or usernames taken
 * from request bodies or path variables.
 */
public final class AuthenticatedUser {

  private AuthenticatedUser() {}

  /**
   * The username of the authenticated principal, or empty when the request carries no valid token.
   */
  public static Optional<String> currentUsername() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null || !authentication.isAuthenticated()) {
      return Optional.empty();
    }
    Object principal = authentication.getPrincipal();
    return switch (principal) {
      case String username -> Optional.of(username);
      case UserDetails userDetails -> Optional.of(userDetails.getUsername());
      case null -> Optional.empty();
      default -> Optional.empty();
    };
  }

  /**
   * The authenticated username, or a 401 when the request is unauthenticated.
   */
  public static String requireUsername() {
    return currentUsername()
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required"));
  }

  /**
   * Requires the authenticated principal to be the given username: 401 when unauthenticated, 403
   * when the principal is a different user.
   */
  public static void requireUsernameEquals(String expectedUsername) {
    String actualUsername = requireUsername();
    if (!actualUsername.equalsIgnoreCase(expectedUsername)) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Authenticated user does not match the requested user");
    }
  }
}
