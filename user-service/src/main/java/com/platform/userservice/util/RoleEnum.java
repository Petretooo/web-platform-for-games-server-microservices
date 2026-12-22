package com.platform.userservice.util;

/**
 * The platform roles an account can hold, persisted by name.
 */
public enum RoleEnum {

  /**
   * The default role every new account gets.
   */
  ROLE_USER,

  /**
   * Project-manager role.
   */
  ROLE_PM,

  /**
   * Administrator role.
   */
  ROLE_ADMIN
}
