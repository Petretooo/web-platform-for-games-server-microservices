package security.dto.request;

import java.util.Set;
import lombok.Getter;
import lombok.Setter;

/**
 * The sign-up request: the identity chosen at the registration form plus the requested roles.
 */
@Getter
@Setter
public class SignUpForm {

  /**
   * The username chosen at sign-up; it must be free across the platform.
   */
  private String username;

  /**
   * The email chosen at sign-up.
   */
  private String email;

  /**
   * The roles requested at sign-up; the platform registers the user as ROLE_USER regardless.
   */
  private Set<String> role;

  /**
   * The plain password chosen at sign-up; the authentication service encodes it before creation.
   */
  private String password;
}
