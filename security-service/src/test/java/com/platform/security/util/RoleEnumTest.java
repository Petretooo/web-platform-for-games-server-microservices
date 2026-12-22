package com.platform.security.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link RoleEnum}: the enum carries the three platform roles, and the name of each
 * constant is the granted authority name on the wire.
 */
class RoleEnumTest {

  @Test
  void testEveryRoleIsPresent() {

    RoleEnum[] roles = RoleEnum.values();

    assertThat(roles).containsExactly(RoleEnum.ROLE_USER, RoleEnum.ROLE_PM, RoleEnum.ROLE_ADMIN);
  }

  @Test
  void testValueOfResolvesEveryRoleByItsName() {

    assertThat(RoleEnum.valueOf("ROLE_USER")).isEqualTo(RoleEnum.ROLE_USER);
    assertThat(RoleEnum.valueOf("ROLE_PM")).isEqualTo(RoleEnum.ROLE_PM);
    assertThat(RoleEnum.valueOf("ROLE_ADMIN")).isEqualTo(RoleEnum.ROLE_ADMIN);
  }
}
