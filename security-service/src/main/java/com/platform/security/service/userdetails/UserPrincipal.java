package com.platform.security.service.userdetails;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.platform.security.model.User;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * The authenticated principal of the platform: the user fields plus the role names as granted
 * authorities. The password hash is never serialized (@JsonIgnore), and equality is based on the
 * user id alone.
 */
public class UserPrincipal implements UserDetails {

  /**
   * The version id of the serializable principal.
   */
  private static final long serialVersionUID = 1L;

  /**
   * The id of the user.
   */
  private String id;

  /**
   * The username of the user.
   */
  private String username;

  /**
   * The email of the user.
   */
  private String email;

  /**
   * The password hash of the user; never serialized to the wire.
   */
  @JsonIgnore private String password;

  /**
   * The granted authorities built from the role names.
   */
  private Collection<? extends GrantedAuthority> authorities;

  /**
   * Constructs the principal over the user fields and the granted authorities.
   *
   * @param id the id of the user
   * @param username the username of the user
   * @param email the email of the user
   * @param password the password hash of the user
   * @param authorities the granted authorities built from the role names
   */
  public UserPrincipal(
      String id,
      String username,
      String email,
      String password,
      Collection<? extends GrantedAuthority> authorities) {
    this.id = id;
    this.username = username;
    this.email = email;
    this.password = password;
    // Defensive copy: the caller's collection must not mutate this principal.
    this.authorities = authorities == null ? List.of() : List.copyOf(authorities);
  }

  /**
   * Builds the principal from a user: the roles become simple granted authorities named after the
   * role enum.
   *
   * @param user the user whose fields and roles become the principal
   * @return the principal authenticating the user
   */
  public static UserPrincipal build(User user) {

    List<GrantedAuthority> authorities =
        user.getRoles().stream()
            .map(role -> new SimpleGrantedAuthority(role.getRole().name()))
            .collect(Collectors.toList());

    UserPrincipal userPrinciple =
        new UserPrincipal(
            user.getUserId(), user.getUsername(), user.getEmail(), user.getPassword(), authorities);
    return userPrinciple;
  }

  /**
   * Returns the id of the user.
   *
   * @return the user id
   */
  public String getId() {
    return id;
  }

  /**
   * Returns the email of the user.
   *
   * @return the user email
   */
  public String getEmail() {
    return email;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public String getUsername() {
    return username;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public String getPassword() {
    return password;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return authorities;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public boolean isAccountNonExpired() {
    return true;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public boolean isAccountNonLocked() {
    return true;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public boolean isCredentialsNonExpired() {
    return true;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public boolean isEnabled() {
    return true;
  }

  /**
   * Compares two principals by user id alone.
   *
   * @param other the object to compare against
   * @return true when both are principals of the same user id
   */
  @Override
  public boolean equals(Object other) {

    if (this == other) {
      return true;
    }

    boolean sameType = other != null && getClass() == other.getClass();
    if (!sameType) {
      return false;
    }

    UserPrincipal userPrinciple = (UserPrincipal) other;
    return Objects.equals(id, userPrinciple.id);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id);
  }
}
