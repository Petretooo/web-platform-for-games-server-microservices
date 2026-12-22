package com.platform.security.model;

import lombok.Data;

/**
 * The permission attached to a role.
 */
@Data
public class Permission {

  /**
   * The id of the permission, assigned by the user service.
   */
  private String permissionId;

  /**
   * The name of the permission.
   */
  private String permission;
}
