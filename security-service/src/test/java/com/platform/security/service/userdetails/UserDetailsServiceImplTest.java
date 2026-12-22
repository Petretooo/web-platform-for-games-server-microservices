package com.platform.security.service.userdetails;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.security.client.UserServiceClient;
import com.platform.security.model.Role;
import com.platform.security.model.User;
import com.platform.security.util.RoleEnum;
import com.platform.security.util.UserServiceException;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.client.RestClientException;

class UserDetailsServiceImplTest {

  private static final String INTERNAL_URL =
      "http://user-service/api/v1/internal/users/by-username/{username}";

  @Mock private UserServiceClient userServiceClient;

  @InjectMocks private UserDetailsServiceImpl userDetailsService;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
  }

  private static User user(String username) {
    return new User(
        "user-id-1",
        username,
        username + "@example.com",
        "hashed-password",
        Set.of(new Role(RoleEnum.ROLE_USER), new Role(RoleEnum.ROLE_PM)),
        null,
        null);
  }

  @Test
  void loadsUserFromInternalEndpointAndMapsRolesToAuthorities() {
    when(userServiceClient.findInternalByUsername(anyString())).thenReturn(user("petar"));

    UserDetails loaded = userDetailsService.loadUserByUsername("petar");

    assertEquals("petar", loaded.getUsername());
    assertEquals("petar@example.com", ((UserPrinciple) loaded).getEmail());
    assertEquals("hashed-password", loaded.getPassword());
    assertEquals(2, loaded.getAuthorities().size());
    assertTrue(
        loaded.getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals(RoleEnum.ROLE_USER.name())));
    assertTrue(
        loaded.getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals(RoleEnum.ROLE_PM.name())));

    // The password hash may only ever be fetched through the internal endpoint.
    verify(userServiceClient).findInternalByUsername("petar");
  }

  @Test
  void missingUserThrowsUsernameNotFound() {
    when(userServiceClient.findInternalByUsername(anyString())).thenReturn(null);

    assertThrows(
        UsernameNotFoundException.class, () -> userDetailsService.loadUserByUsername("ghost"));
  }

  @Test
  void userLookupFailureIsWrappedInUserServiceException() {
    when(userServiceClient.findInternalByUsername(anyString()))
        .thenThrow(new RestClientException("connection refused"));

    UserServiceException ex =
        assertThrows(
            UserServiceException.class, () -> userDetailsService.loadUserByUsername("petar"));
    assertTrue(ex.getMessage().contains("connection refused"));
  }
}
