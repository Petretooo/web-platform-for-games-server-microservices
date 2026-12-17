package userserivice.service.user;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import userserivice.model.Role;
import userserivice.model.User;
import userserivice.repository.user.UserRepository;
import userserivice.util.RoleEnum;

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
  @Override
  public User createUser(User user) {

    Set<Role> defaultRoles = new HashSet<>();
    defaultRoles.add(new Role(RoleEnum.ROLE_USER));
    user.setRoles(defaultRoles);

    User savedUser = userRepository.save(user);
    return savedUser;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void remove(String userId) {
    userRepository.deleteById(userId);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public List<User> getAllUsers() {

    List<User> users = userRepository.findAll();
    return users;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public Optional<User> findUserById(String userId) {

    Optional<User> user = userRepository.findById(userId);
    return user;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public Optional<User> findUserByName(String username) {

    Optional<User> user = userRepository.findByUsername(username);
    return user;
  }
}
