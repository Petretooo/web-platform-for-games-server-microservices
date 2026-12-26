package com.platform.security.dto.response;

import java.util.List;

/**
 * The minimal current-user representation (SEC-12): the identity and authorities of the
 * authenticated principal, without email or any credential material. Clients use it to decide
 * which UI actions to show; the backend remains authoritative for every action.
 *
 * @param userId generated UUID identifying the account
 * @param username the authenticated username
 * @param authorities the granted authority names (roles)
 */
public record CurrentUserResponse(String userId, String username, List<String> authorities) {

  /** Defensive copy: the caller's list must not mutate this immutable representation. */
  public CurrentUserResponse {
    authorities = authorities == null ? List.of() : List.copyOf(authorities);
  }
}
