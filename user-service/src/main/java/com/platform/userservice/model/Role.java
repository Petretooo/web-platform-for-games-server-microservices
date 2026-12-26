package com.platform.userservice.model;

import com.platform.userservice.util.RoleEnum;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

/**
 * A platform role: one of the {@link RoleEnum} values, granting the permissions of its
 * role_permission join.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
public class Role {

  /**
   * Generated UUID identifying the role.
   */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column
  private String roleId;

  /**
   * The role name, persisted as its enum constant.
   */
  // Field name matches the type name on purpose: the getter is the JSON
  // key of the internal credentials wire contract (CI-04 PMD suppression).
  @SuppressWarnings("PMD.AvoidFieldNameMatchingTypeName")
  @Enumerated(EnumType.STRING)
  @Column(length = 20)
  private RoleEnum role;

  /**
   * Permissions granted by this role, mapped through the role_permission join table.
   */
  @ManyToMany
  @JoinTable(
      name = "role_permission",
      joinColumns = @JoinColumn(name = "role_id"),
      inverseJoinColumns = @JoinColumn(name = "permission_id"))
  private Set<Permission> permissions;

  /**
   * Constructs a role for the given role name.
   *
   * @param role the role name
   */
  public Role(RoleEnum role) {
    this.role = role;
  }
}
