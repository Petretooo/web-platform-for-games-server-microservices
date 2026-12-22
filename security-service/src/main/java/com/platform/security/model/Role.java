package com.platform.security.model;

import com.platform.security.util.RoleEnum;
import java.util.Set;
import lombok.Data;

/**
 * The role granted to a user: the role enum plus the permissions attached to it.
 */
@Data
public class Role {

  /**
   * The id of the role, assigned by the user service.
   */
  private String roleId;

  /**
   * The name of the role.
   */
  private RoleEnum role;

  /**
   * The permissions attached to the role.
   */
  Set<Permission> permissions;

  /**
   * Constructs the role from the role enum.
   *
   * @param role the name of the role
   */
  public Role(RoleEnum role) {
    this.role = role;
  }

  /**
   * Constructs the empty role for the wire creator.
   */
  public Role() {}
}
