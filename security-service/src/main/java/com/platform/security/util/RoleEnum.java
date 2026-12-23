package com.platform.security.util;

/**
 * The roles of the platform; the name of the enum constant is the granted authority name.
 */
public enum RoleEnum {

  /**
   * The default role every registered user receives.
   */
  ROLE_USER,

  /**
   * Moderator role: read + edit permissions (SEC-12).
   */
  ROLE_PM,

  /**
   * Administrator role: read, create, edit and delete permissions (SEC-12).
   */
  ROLE_ADMIN
}
