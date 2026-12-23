package com.platform.userservice.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.HashSet;
import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

/**
 * A platform account: unique username and email, the BCrypt password hash (write-only on the wire)
 * and the roles granting the account its permissions.
 */
@Entity
@Table(
    uniqueConstraints = {
      @UniqueConstraint(columnNames = "username"),
      @UniqueConstraint(columnNames = "email")
    })
@Getter
@Setter
@NoArgsConstructor
public class User {

  /**
   * Generated UUID identifying the account.
   */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column
  private String userId;

  /**
   * Unique login name, at most 20 characters.
   */
  @NotBlank
  @Size(max = 20)
  @Column
  private String username;

  /**
   * Unique email address, at most 50 characters.
   */
  @NotBlank
  @Size(max = 50)
  @Email
  @Column
  private String email;

  /**
   * BCrypt password hash. Never serialized in API responses; still accepted on inbound POST
   * bodies (signup) thanks to WRITE_ONLY.
   */
  @NotBlank
  @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
  @Column
  private String password;

  /**
   * Roles granting the account its permissions; loaded lazily. Roles are seeded reference data
   * shared by every account, so they are never cascaded: deleting a user must not delete a
   * role, and creating a user must not persist a duplicate role row (CODE-04).
   */
  @ManyToMany(fetch = FetchType.LAZY)
  @JoinTable(
      name = "user_role",
      joinColumns = @JoinColumn(name = "user_id"),
      inverseJoinColumns = @JoinColumn(name = "role_id"))
  private Set<Role> roles = new HashSet<>();

  /**
   * Constructs an account from its signup fields; the id and roles are filled in by persistence
   * and the user service.
   *
   * @param username unique login name
   * @param email unique email address
   * @param password BCrypt password hash
   */
  public User(String username, String email, String password) {
    this.username = username;
    this.email = email;
    this.password = password;
  }
}
