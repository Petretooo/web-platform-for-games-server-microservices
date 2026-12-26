package com.platform.security.dto.response;

import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;

/**
 * The sign-in response: the platform JWT, its type, the user identity
 * and the granted authorities. Immutable (API-01); the wire keys
 * {@code accessToken} and {@code tokenType} are the record component
 * names and must not change. Authorities serialize as
 * {@code {"authority": "..."}} objects, which the frontend reads.
 *
 * @param accessToken the platform JWT issued for the signed-in user
 * @param tokenType the token type; always {@code "Bearer"}
 * @param userId the id of the signed-in user
 * @param username the username of the signed-in user
 * @param authorities the granted authorities of the signed-in user
 */
public record JwtResponse(
    String accessToken,
    String tokenType,
    String userId,
    String username,
    Collection<? extends GrantedAuthority> authorities) {

  /** Defensive copy: the caller's collection must not mutate this immutable response. */
  public JwtResponse {
    authorities = authorities == null ? List.of() : List.copyOf(authorities);
  }

  /** The token type reported to the client. Wire contract: always "Bearer". */
  public static final String TOKEN_TYPE = "Bearer";

  /**
   * Constructs the response over the issued token and the user identity,
   * defaulting the token type to {@code "Bearer"}.
   *
   * @param accessToken the platform JWT issued for the user
   * @param userId the id of the signed-in user
   * @param username the username of the signed-in user
   * @param authorities the granted authorities of the signed-in user
   */
  public JwtResponse(
      String accessToken,
      String userId,
      String username,
      Collection<? extends GrantedAuthority> authorities) {

    this(accessToken, TOKEN_TYPE, userId, username, authorities);
  }
}
