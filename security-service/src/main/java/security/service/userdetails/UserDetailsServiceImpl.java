package security.service.userdetails;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import security.model.User;
import security.util.UserServiceException;

/**
 * The user details service of the platform: it loads the user behind a username from the user
 * service's internal endpoint — the only place besides sign-in allowed to fetch password hashes —
 * and maps the roles to the granted authorities.
 */
@Service
public class UserDetailsServiceImpl implements UserDetailsService {

  /**
   * The user service endpoint returning one user including the password hash. Wire contract: the
   * api-gateway blocks /api/v1/users/internal/** from outside; only this call (and sign-in) may
   * fetch password hashes. Must not change.
   */
  static final String INTERNAL_USER_URL = "http://user-service/api/v1/users/internal/{username}";

  /**
   * The load-balanced template calling the user service.
   */
  private final RestTemplate restTemplate;

  /**
   * Constructs the user details service over the REST template.
   *
   * @param restTemplate the template calling the user service
   */
  public UserDetailsServiceImpl(RestTemplate restTemplate) {
    this.restTemplate = restTemplate;
  }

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

  /**
   * Loads the user including the password hash from the internal endpoint of the user service.
   *
   * @param username the username to look up
   * @return the user carrying the password hash, or null when the user service returns none
   */
  private User fetchInternalUser(String username) {

    User user;
    try {
      user = restTemplate.getForObject(INTERNAL_USER_URL, User.class, username);
    } catch (Exception exception) {
      throw new UserServiceException(exception.getMessage());
    }
    return user;
  }
}
