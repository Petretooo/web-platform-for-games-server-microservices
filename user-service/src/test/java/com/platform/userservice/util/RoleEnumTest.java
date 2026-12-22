package com.platform.userservice.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link RoleEnum}: the platform defines exactly three roles, and each must resolve
 * from its name for persistence and wire payloads.
 */
class RoleEnumTest {

  private static final String ADMIN_ROLE_NAME = "ROLE_ADMIN";

  @Test
  void testRolesAreUserPmAndAdmin() {

    RoleEnum[] roles = RoleEnum.values();

    assertThat(roles).containsExactly(RoleEnum.ROLE_USER, RoleEnum.ROLE_PM, RoleEnum.ROLE_ADMIN);
  }

  @Test
  void testRoleResolvesFromItsName() {

    RoleEnum role = RoleEnum.valueOf(ADMIN_ROLE_NAME);

    assertThat(role).isEqualTo(RoleEnum.ROLE_ADMIN);
  }
}
