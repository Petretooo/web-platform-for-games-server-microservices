package security.dto.response;

import java.util.Collection;
import org.springframework.security.core.GrantedAuthority;

/**
 * The sign-in response: the platform JWT, its type, the user identity and the granted
 * authorities. The accessors name the wire keys — {@code accessToken} and {@code tokenType} — so
 * they stay hand-written; the wire contract must not change.
 */
public class JwtResponse {

  /**
   * The token type reported to the client. Wire contract: always "Bearer"; must not change.
   */
  static final String TOKEN_TYPE = "Bearer";

  /**
   * The platform JWT issued for the signed-in user.
   */
  private String token;

  /**
   * The token type; reported under the {@code tokenType} wire key.
   */
  private String type = TOKEN_TYPE;

  /**
   * The id of the signed-in user.
   */
  private String userId;

  /**
   * The username of the signed-in user.
   */
  private String username;

  /**
   * The granted authorities of the signed-in user.
   */
  private Collection<? extends GrantedAuthority> authorities;

  /**
   * Constructs the sign-in response over the issued token and the user identity.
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
    this.token = accessToken;
    this.userId = userId;
    this.username = username;
    this.authorities = authorities;
  }

  /**
   * Returns the platform JWT.
   *
   * @return the token under the {@code accessToken} wire key
   */
  public String getAccessToken() {
    return token;
  }

  /**
   * Sets the platform JWT.
   *
   * @param accessToken the token to set
   */
  public void setAccessToken(String accessToken) {
    this.token = accessToken;
  }

  /**
   * Returns the token type.
   *
   * @return the type under the {@code tokenType} wire key
   */
  public String getTokenType() {
    return type;
  }

  /**
   * Sets the token type.
   *
   * @param tokenType the type to set
   */
  public void setTokenType(String tokenType) {
    this.type = tokenType;
  }

  /**
   * Returns the id of the signed-in user.
   *
   * @return the user id
   */
  public String getUserId() {
    return userId;
  }

  /**
   * Sets the id of the signed-in user.
   *
   * @param userId the user id to set
   */
  public void setUserId(String userId) {
    this.userId = userId;
  }

  /**
   * Returns the username of the signed-in user.
   *
   * @return the username
   */
  public String getUsername() {
    return username;
  }

  /**
   * Sets the username of the signed-in user.
   *
   * @param username the username to set
   */
  public void setUsername(String username) {
    this.username = username;
  }

  /**
   * Returns the granted authorities of the signed-in user.
   *
   * @return the granted authorities
   */
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return authorities;
  }
}
