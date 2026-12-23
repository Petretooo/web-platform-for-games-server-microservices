package com.platform.userservice.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.platform.common.api.ApiErrorAutoConfiguration;
import com.platform.userservice.config.MethodSecurityConfig;
import com.platform.userservice.service.user.UserService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Role matrix for the admin actions (SEC-12): listing and deleting users require ROLE_ADMIN.
 * The backend is authoritative - the UI only hides the actions.
 */
@WebMvcTest(UserController.class)
@Import({MethodSecurityConfig.class, ApiErrorAutoConfiguration.class})
class UserControllerRoleMatrixTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private UserService userService;

  @Test
  @WithMockUser(username = "regular", roles = "USER")
  void listUsersIsForbiddenForRegularUsers() throws Exception {
    mockMvc.perform(get("/api/v1/users")).andExpect(status().isForbidden());
  }

  @Test
  void listUsersIsUnauthorizedWhenUnauthenticated() throws Exception {
    mockMvc.perform(get("/api/v1/users")).andExpect(status().isUnauthorized());
  }

  @Test
  @WithMockUser(username = "boss", roles = "ADMIN")
  void listUsersIsAllowedForAdmins() throws Exception {
    when(userService.getAllUsers()).thenReturn(List.of());
    mockMvc.perform(get("/api/v1/users")).andExpect(status().isOk());
  }

  @Test
  @WithMockUser(username = "regular", roles = "USER")
  void deleteUserIsForbiddenForRegularUsers() throws Exception {
    mockMvc.perform(delete("/api/v1/users/user-1")).andExpect(status().isForbidden());
  }

  @Test
  @WithMockUser(username = "boss", roles = "ADMIN")
  void deleteUserIsAllowedForAdmins() throws Exception {
    mockMvc.perform(delete("/api/v1/users/user-1")).andExpect(status().isNoContent());
  }
}
