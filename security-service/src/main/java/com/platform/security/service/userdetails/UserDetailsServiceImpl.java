package com.platform.security.service.userdetails;

import com.platform.security.client.UserServiceClient;
import com.platform.security.model.User;
import com.platform.security.util.UserServiceException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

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
  public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {

    User user = fetchInternalUser(username);

    boolean userFound = user != null;
    if (!userFound) {
      throw new UsernameNotFoundException("User Not Found with -> username or email : " + username);
    }

    return UserPrincipal.build(user);
  }

  private User fetchInternalUser(String username) {

    User user;
    try {
      user = userServiceClient.findInternalByUsername(username);
    } catch (org.springframework.web.client.HttpStatusCodeException exception) {
      // API-03: a 404 means the user does not exist, not an upstream outage.
      if (UserServiceClient.isNotFound(exception)) {
        throw new UsernameNotFoundException(
            "User Not Found with -> username or email : " + username, exception);
      }
      throw new UserServiceException(exception.getMessage(), exception);
    } catch (RestClientException exception) {
      throw new UserServiceException(exception.getMessage(), exception);
    }
    return user;
  }
}
