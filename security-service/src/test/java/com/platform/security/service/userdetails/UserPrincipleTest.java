package com.platform.security.service.userdetails;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.platform.security.model.Role;
import com.platform.security.model.User;
import com.platform.security.util.RoleEnum;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class UserPrincipleTest {

  private static User user(String userId, String username) {
    return new User(
        userId,
        username,
        username + "@example.com",
        "hashed-password",
        Set.of(new Role(RoleEnum.ROLE_USER), new Role(RoleEnum.ROLE_ADMIN)),
        null,
        null);
  }

  @Test
  void buildMapsUserFieldsAndRoleNames() {
    UserPrinciple principal = UserPrinciple.build(user("user-id-1", "petar"));

    assertEquals("user-id-1", principal.getId());
    assertEquals("petar", principal.getUsername());
    assertEquals("petar@example.com", principal.getEmail());
    assertEquals("hashed-password", principal.getPassword());

    Set<String> authorities =
        principal.getAuthorities().stream().map(a -> a.getAuthority()).collect(Collectors.toSet());
    assertEquals(Set.of(RoleEnum.ROLE_USER.name(), RoleEnum.ROLE_ADMIN.name()), authorities);
  }

  @Test
  void accountIsAlwaysActive() {
    UserPrinciple principal = UserPrinciple.build(user("user-id-1", "petar"));

    assertTrue(principal.isAccountNonExpired());
    assertTrue(principal.isAccountNonLocked());
    assertTrue(principal.isCredentialsNonExpired());
    assertTrue(principal.isEnabled());
  }

  @Test
  void equalityIsBasedOnUserIdOnly() {
    UserPrinciple first = UserPrinciple.build(user("same-id", "alice"));
    UserPrinciple sameIdDifferentName = UserPrinciple.build(user("same-id", "bob"));
    UserPrinciple differentId = UserPrinciple.build(user("other-id", "alice"));

    assertEquals(first, sameIdDifferentName);
    assertNotEquals(first, differentId);
    assertNotEquals(first, null);
    assertNotEquals(first, "not a user principle");
    assertFalse(first.equals(new Object()));
  }
}
