package com.platform.userservice.service.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.userservice.model.Role;
import com.platform.userservice.model.User;
import com.platform.userservice.repository.role.RoleRepository;
import com.platform.userservice.repository.user.UserRepository;
import com.platform.userservice.util.RoleEnum;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link UserServiceImpl}: account creation with the default role, deletion,
 * listing and the optional lookups, all against a mocked repository.
 */
@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

  private static final String USERNAME = "smoketest";

  private static final String OTHER_USERNAME = "otheruser";

  private static final String EMAIL = "smoketest@example.com";

  private static final String PASSWORD =
      "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

  private static final String USER_ID = "userId";

  private static final RoleEnum DEFAULT_ROLE = RoleEnum.ROLE_USER;

  private static final int SINGLE_ELEMENT_COUNT = 1;

  private static final int TWO_ELEMENT_COUNT = 2;

  @Mock private UserRepository userRepository;

  @Mock private RoleRepository roleRepository;

  @InjectMocks private UserServiceImpl userService;

  @Test
  void testCreateUserAssignsTheSeededDefaultRoleAndPersists() {

    Role seededRole = new Role(DEFAULT_ROLE);
    when(roleRepository.findFirstByRole(DEFAULT_ROLE)).thenReturn(Optional.of(seededRole));
    User incomingUser = newUser(USERNAME);
    when(userRepository.saveAndFlush(incomingUser)).thenReturn(incomingUser);

    User createdUser = userService.createUser(incomingUser);

    ArgumentCaptor<User> savedUserCaptor = ArgumentCaptor.forClass(User.class);
    verify(userRepository).saveAndFlush(savedUserCaptor.capture());

    User savedUser = savedUserCaptor.getValue();
    Set<Role> assignedRoles = savedUser.getRoles();
    int roleCount = assignedRoles.size();
    assertThat(roleCount).isEqualTo(SINGLE_ELEMENT_COUNT);
    // The seeded row itself is attached - no fresh Role is persisted per account (CODE-04).
    assertThat(assignedRoles).containsExactly(seededRole);

    assertThat(createdUser).isSameAs(incomingUser);
  }

  @Test
  void testCreateUserFailsWhenTheDefaultRoleIsNotSeeded() {

    when(roleRepository.findFirstByRole(DEFAULT_ROLE)).thenReturn(Optional.empty());
    User incomingUser = newUser(USERNAME);

    org.junit.jupiter.api.Assertions.assertThrows(
        IllegalStateException.class, () -> userService.createUser(incomingUser));

    verify(userRepository, org.mockito.Mockito.never()).saveAndFlush(any());
  }

  @Test
  void testCreateUserDiscardsClientSuppliedId() {

    when(roleRepository.findFirstByRole(DEFAULT_ROLE))
        .thenReturn(Optional.of(new Role(DEFAULT_ROLE)));
    User incomingUser = newUser(USERNAME);
    incomingUser.setUserId("client-chosen-id");
    when(userRepository.saveAndFlush(incomingUser)).thenReturn(incomingUser);

    userService.createUser(incomingUser);

    ArgumentCaptor<User> savedUserCaptor = ArgumentCaptor.forClass(User.class);
    verify(userRepository).saveAndFlush(savedUserCaptor.capture());
    assertThat(savedUserCaptor.getValue().getUserId()).isNull();
  }

  @Test
  void testCreateUserRejectsNonBcryptPassword() {

    User incomingUser = newUser(USERNAME);
    incomingUser.setPassword("Passw0rd!");

    org.junit.jupiter.api.Assertions.assertThrows(
        IllegalArgumentException.class, () -> userService.createUser(incomingUser));

    verify(userRepository, org.mockito.Mockito.never()).saveAndFlush(any());
  }

  @Test
  void testRemoveDeletesTheUserById() {

    userService.removeUser(USER_ID);

    verify(userRepository).deleteById(USER_ID);
  }

  @Test
  void testGetAllUsersReturnsEveryPersistedUser() {

    User firstUser = newUser(USERNAME);
    User secondUser = newUser(OTHER_USERNAME);
    List<User> persistedUsers = List.of(firstUser, secondUser);
    when(userRepository.findAllWithRoles()).thenReturn(persistedUsers);

    List<User> users = userService.getAllUsers();

    verify(userRepository).findAllWithRoles();
    int userCount = users.size();
    assertThat(userCount).isEqualTo(TWO_ELEMENT_COUNT);
  }

  @Test
  void testFindUserByIdReturnsTheUserWhenPresent() {

    User persistedUser = newUser(USERNAME);
    Optional<User> foundUser = Optional.of(persistedUser);
    when(userRepository.findById(USER_ID)).thenReturn(foundUser);

    Optional<User> user = userService.findUserById(USER_ID);

    verify(userRepository).findById(USER_ID);
    boolean userPresent = user.isPresent();
    assertThat(userPresent).isTrue();

    User foundUserResult = user.get();
    String foundUsername = foundUserResult.getUsername();
    assertThat(foundUsername).isEqualTo(USERNAME);
  }

  @Test
  void testFindUserByIdIsEmptyWhenNoUserHasTheId() {

    Optional<User> noUser = Optional.empty();
    when(userRepository.findById(USER_ID)).thenReturn(noUser);

    Optional<User> user = userService.findUserById(USER_ID);

    boolean userPresent = user.isPresent();
    assertThat(userPresent).isFalse();
  }

  @Test
  void testFindUserByNameReturnsTheUserWhenPresent() {

    User persistedUser = newUser(USERNAME);
    Optional<User> foundUser = Optional.of(persistedUser);
    when(userRepository.findByUsername(USERNAME)).thenReturn(foundUser);

    Optional<User> user = userService.findUserByUsername(USERNAME);

    verify(userRepository).findByUsername(USERNAME);
    boolean userPresent = user.isPresent();
    assertThat(userPresent).isTrue();

    User foundUserResult = user.get();
    String foundUsername = foundUserResult.getUsername();
    assertThat(foundUsername).isEqualTo(USERNAME);
  }

  @Test
  void testFindUserByNameIsEmptyWhenNoUserHasTheName() {

    Optional<User> noUser = Optional.empty();
    when(userRepository.findByUsername(USERNAME)).thenReturn(noUser);

    Optional<User> user = userService.findUserByUsername(USERNAME);

    boolean userPresent = user.isPresent();
    assertThat(userPresent).isFalse();
  }

  private static User newUser(String username) {
    User user = new User(username, EMAIL, PASSWORD);
    return user;
  }
}
