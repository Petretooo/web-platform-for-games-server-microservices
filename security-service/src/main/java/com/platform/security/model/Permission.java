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
  // Field name matches the type name on purpose: the getter is the JSON
  // key of the internal credentials wire contract (CI-04 PMD suppression).
  @SuppressWarnings("PMD.AvoidFieldNameMatchingTypeName")
  private String permission;
}
