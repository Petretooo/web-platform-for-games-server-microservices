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
   * The project manager role.
   */
  ROLE_PM,

  /**
   * The administrator role.
   */
  ROLE_ADMIN
}
