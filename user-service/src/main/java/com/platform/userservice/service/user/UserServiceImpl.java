package com.platform.userservice.service.user;

import com.platform.userservice.model.Role;
import com.platform.userservice.model.User;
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
@Transactional
public class UserServiceImpl implements UserService {

  /**
   * Repository persisting and retrieving users.
   */
  private final UserRepository userRepository;

  /**
   * Constructs the user service over the repository that persists users.
   *
   * @param userRepository the repository storing and retrieving users
   */
  public UserServiceImpl(UserRepository userRepository) {
    this.userRepository = userRepository;
  }

  /**
   * {@inheritDoc}
   */
  /** BCrypt hash shape ($2a$/$2b$/$2y$ + cost + 53-char salt/hash); only hashes are accepted. */
  private static final java.util.regex.Pattern BCRYPT_HASH =
      java.util.regex.Pattern.compile("^\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}$");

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
    user.setRoles(Set.of(new Role(RoleEnum.ROLE_USER)));
    return userRepository.save(user);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void removeUser(String userId) {
    userRepository.deleteById(userId);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public List<User> getAllUsers() {
    return userRepository.findAll();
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
