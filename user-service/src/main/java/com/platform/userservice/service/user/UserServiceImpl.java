package com.platform.userservice.service.user;

import com.platform.userservice.model.Role;
import com.platform.userservice.model.User;
import com.platform.userservice.repository.role.RoleRepository;
import com.platform.userservice.repository.user.UserRepository;
import com.platform.userservice.util.RoleEnum;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * User service backed by the JPA repository: every new account gets the default {@code ROLE_USER}
 * role, and lookups return optionals so callers map absence to their own response contract.
 */
@Service
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

  /**
   * Repository persisting and retrieving users.
   */
  private final UserRepository userRepository;

  /**
   * Repository of the seeded roles attached to new accounts.
   */
  private final RoleRepository roleRepository;

  /**
   * Constructs the user service over the repositories that persist users and seed roles.
   *
   * @param userRepository the repository storing and retrieving users
   * @param roleRepository the repository of the seeded roles
   */
  public UserServiceImpl(UserRepository userRepository, RoleRepository roleRepository) {
    this.userRepository = userRepository;
    this.roleRepository = roleRepository;
  }

  /**
   * {@inheritDoc}
   */
  /** BCrypt hash shape ($2a$/$2b$/$2y$ + cost + 53-char salt/hash); only hashes are accepted. */
  private static final java.util.regex.Pattern BCRYPT_HASH =
      java.util.regex.Pattern.compile("^\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}$");

  @Transactional
  @Override
  public User createUser(User user) {
    // SEC-06: ids are server-generated and roles are server-controlled; a caller must not
    // choose either, even through the internal create path. The password must already be a
    // BCrypt hash (security-service encodes it before calling): plaintext or arbitrary
    // non-hash values are rejected here instead of being stored as credentials.
    if (user.getPassword() == null || !BCRYPT_HASH.matcher(user.getPassword()).matches()) {
      throw new IllegalArgumentException("Password must be a BCrypt hash");
    }
    user.setUserId(null);
    // Attach the seeded ROLE_USER row instead of persisting a fresh Role per account
    // (CODE-04): roles are shared reference data, and User.roles no longer cascades.
    Role defaultRole =
        roleRepository
            .findFirstByRole(RoleEnum.ROLE_USER)
            .orElseThrow(() ->
                new IllegalStateException("Default role " + RoleEnum.ROLE_USER + " is not seeded"));
    user.setRoles(Set.of(defaultRole));
    try {
      // Flush inside the transaction: with @Transactional the plain save()
      // would defer the unique-index violation to commit, past this catch.
      return userRepository.saveAndFlush(user);
    } catch (org.springframework.dao.DataIntegrityViolationException exception) {
      // SEC-11: the unique indexes on username/email are the arbiter for
      // concurrent sign-ups; the loser gets a stable 409, not a 500.
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.CONFLICT,
          "Username or email is already taken",
          exception);
    }
  }

  /**
   * {@inheritDoc}
   */
  @Transactional
  @Override
  public void removeUser(String userId) {
    userRepository.deleteById(userId);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public List<User> getAllUsers() {
    return userRepository.findAllWithRoles();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public Optional<User> findUserById(String userId) {
    return userRepository.findById(userId);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public Optional<User> findUserByUsername(String username) {
    return userRepository.findByUsername(username);
  }
}
