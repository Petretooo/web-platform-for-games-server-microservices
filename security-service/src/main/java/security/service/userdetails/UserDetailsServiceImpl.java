package security.service.userdetails;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import security.client.UserServiceClient;
import security.model.User;
import security.util.UserServiceException;

/**
 * The user details service of the platform: it loads the user behind a username from the user
 * service's internal endpoint — the only place besides sign-in allowed to fetch password hashes —
 * and maps the roles to the granted authorities.
 */
@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

  /**
   * The load-balanced template calling the user service.
   */
  private final UserServiceClient userServiceClient;

  /**
   * {@inheritDoc}
   *
   * @throws UsernameNotFoundException when the user service returns no user for the username
   */
  @Override
  @Transactional
  public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {

    User user = fetchInternalUser(username);

    boolean userFound = user != null;
    if (!userFound) {
      throw new UsernameNotFoundException("User Not Found with -> username or email : " + username);
    }

    return UserPrinciple.build(user);
  }

  private User fetchInternalUser(String username) {

    User user;
    try {
      user = userServiceClient.findInternalByUsername(username);
    } catch (Exception exception) {
      throw new UserServiceException(exception.getMessage());
    }
    return user;
  }
}
