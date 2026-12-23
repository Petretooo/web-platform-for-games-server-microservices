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
   * Moderator role: read + edit permissions (SEC-12).
   */
  ROLE_PM,

  /**
   * Administrator role: read, create, edit and delete permissions (SEC-12).
   */
  ROLE_ADMIN
}
